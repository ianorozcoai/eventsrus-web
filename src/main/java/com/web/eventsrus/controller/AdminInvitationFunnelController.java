package com.web.eventsrus.controller;

import com.web.eventsrus.admin.AdminSession;
import com.web.eventsrus.backend.BackendApiException;
import com.web.eventsrus.backend.BackendClient;
import jakarta.servlet.http.HttpSession;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Admin "Invitations" page: where people stop in the invitation wizard, and who still owes a payment. */
@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminInvitationFunnelController {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM, h:mm a")
            .withZone(ZoneId.of("Asia/Manila"));

    private final BackendClient backendClient;

    @GetMapping("/invitation-funnel")
    public String funnel(@RequestParam(defaultValue = "30") int days, HttpSession session, Model model) {
        int range = days <= 7 ? 7 : days <= 30 ? 30 : 90;
        model.addAttribute("activePage", "invitation-funnel");
        model.addAttribute("days", range);
        String jwt = AdminSession.token(session);
        if (jwt == null) {
            model.addAttribute("backendUnavailable", true);
            return "admin/invitation-funnel";
        }
        try {
            Map<String, Object> r = backendClient.getInvitationFunnel(jwt, range);
            model.addAttribute("backendUnavailable", false);
            model.addAttribute("r", r);
            long visitors = num(r, "visitors");
            long[] counts = {visitors, num(r, "started"), num(r, "reachedSignIn"), num(r, "signedIn"), num(r, "published")};
            String[] labels = {"Opened the invitation maker", "Typed something (title or details)",
                    "Reached the Google sign-in step", "Signed in with Google", "Sent a payment screenshot"};
            List<Map<String, Object>> steps = new ArrayList<>();
            for (int i = 0; i < counts.length; i++) {
                Map<String, Object> s = new LinkedHashMap<>();
                s.put("label", labels[i]);
                s.put("count", counts[i]);
                s.put("pctOfAll", visitors == 0 ? 0 : counts[i] * 100 / visitors);
                s.put("lost", i == 0 ? 0 : Math.max(0, counts[i - 1] - counts[i]));
                steps.add(s);
            }
            model.addAttribute("steps", steps);
            model.addAttribute("leftRows", rows(r, "leftBeforeSignIn", "lastSeen"));
            model.addAttribute("draftRows", rows(r, "signedInNotPublished", "lastSeen"));
            model.addAttribute("invRows", rows(r, "invitations", "createdAt"));
            List<Map<String, Object>> countryRows = rows(r, "countries", "none");
            for (Map<String, Object> c : countryRows) {
                String code = c.get("country") == null ? "" : String.valueOf(c.get("country"));
                c.put("name", code.isEmpty() ? "Unknown" : new Locale.Builder().setRegion(code).build()
                        .getDisplayCountry(Locale.ENGLISH));
                long v = num(c, "visitors");
                c.put("pctPaid", v == 0 ? 0 : num(c, "paid") * 100 / v);
                c.put("pctSigned", v == 0 ? 0 : num(c, "signedIn") * 100 / v);
            }
            model.addAttribute("countryRows", countryRows);
        } catch (BackendApiException e) {
            model.addAttribute("backendUnavailable", true);
        }
        return "admin/invitation-funnel";
    }

    private static long num(Map<String, Object> r, String key) {
        return r.get(key) instanceof Number n ? n.longValue() : 0L;
    }

    /** The list under key, each row copied with its time turned into Manila time under "when". */
    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> rows(Map<String, Object> r, String key, String timeKey) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (r.get(key) instanceof List<?> list) {
            for (Object o : list) {
                Map<String, Object> row = new LinkedHashMap<>((Map<String, Object>) o);
                try {
                    row.put("when", WHEN.format(Instant.parse(String.valueOf(row.get(timeKey)))));
                } catch (RuntimeException e) {
                    row.put("when", "");
                }
                out.add(row);
            }
        }
        return out;
    }
}
