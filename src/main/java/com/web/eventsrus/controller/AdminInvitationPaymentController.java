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
import java.util.Map;
import java.util.Set;
import org.springframework.web.util.UriUtils;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Admin "Invitation management > Payments": the GCash screenshots buyers sent. Verify keeps the invitation live as
 * paid; Hold hides the public page until it is sorted out. The public link is already live once a screenshot is sent.
 */
@Controller
@RequestMapping("/admin/invitation-payments")
@RequiredArgsConstructor
public class AdminInvitationPaymentController {

    private static final Set<String> TABS = Set.of("SUBMITTED", "VERIFIED", "HELD");
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM, h:mm a")
            .withZone(ZoneId.of("Asia/Manila"));

    private final BackendClient backendClient;

    @GetMapping
    public String list(@RequestParam(defaultValue = "SUBMITTED") String status, HttpSession session, Model model) {
        String tab = TABS.contains(status) ? status : "SUBMITTED";
        model.addAttribute("activePage", "invitation-payments");
        model.addAttribute("tab", tab);
        model.addAttribute("rows", List.of());
        String jwt = AdminSession.token(session);
        if (jwt == null) {
            model.addAttribute("backendUnavailable", true);
            return "admin/invitation-payments";
        }
        try {
            List<Map<String, Object>> rows = new ArrayList<>();
            for (Map<String, Object> r : backendClient.listInvitationPayments(jwt, tab)) {
                Map<String, Object> row = new LinkedHashMap<>(r);
                String type = String.valueOf(r.get("type"));
                row.put("expected", "DEBUT".equals(type) || "WEDDING".equals(type) ? 499 : 99);
                try {
                    row.put("when", WHEN.format(Instant.parse(String.valueOf(r.get("paymentSubmittedAt")))));
                } catch (RuntimeException e) {
                    row.put("when", "");
                }
                addContactLinks(row);
                rows.add(row);
            }
            model.addAttribute("rows", rows);
            model.addAttribute("toCheck", tab.equals("SUBMITTED") ? rows.size()
                    : backendClient.listInvitationPayments(jwt, "SUBMITTED").size());
            model.addAttribute("backendUnavailable", false);
        } catch (BackendApiException e) {
            model.addAttribute("backendUnavailable", true);
        }
        return "admin/invitation-payments";
    }

    /** Ready-made links to reach the buyer: call, SMS, Viber and email, with a short message already written. */
    private static void addContactLinks(Map<String, Object> row) {
        // The page reads these keys, so each must exist (null when the buyer gave no such contact).
        for (String k : new String[] {"telHref", "smsHref", "viberHref", "mailHref"}) {
            row.put(k, null);
        }
        String name = String.valueOf(row.get("ownerName")).trim();
        String first = name.isEmpty() ? "there" : name.split(" ")[0];
        String msg = "Hi " + first + ", this is EventsRUs about your invitation \"" + row.get("title")
                + "\". We could not confirm your GCash payment yet. Could you please send a clear screenshot of the receipt? Thank you!";
        String digits = String.valueOf(row.get("ownerPhone")).replaceAll("[^0-9]", "");
        String intl = digits.startsWith("0") ? "63" + digits.substring(1) : digits;
        if (!intl.isEmpty()) {
            row.put("telHref", "tel:+" + intl);
            row.put("smsHref", "sms:+" + intl + "?body=" + UriUtils.encode(msg, StandardCharsets.UTF_8));
            row.put("viberHref", "viber://chat?number=%2B" + intl);
        }
        String email = row.get("ownerEmail") != null ? String.valueOf(row.get("ownerEmail"))
                : row.get("accountEmail") != null ? String.valueOf(row.get("accountEmail")) : null;
        if (email != null && !email.isBlank()) {
            row.put("mailHref", "mailto:" + email + "?subject=" + UriUtils.encode("Your EventsRUs invitation", StandardCharsets.UTF_8)
                    + "&body=" + UriUtils.encode(msg, StandardCharsets.UTF_8));
        }
    }

    @PostMapping("/{id}/status")
    public String setStatus(@PathVariable Long id, @RequestParam String status, @RequestParam(defaultValue = "SUBMITTED") String tab,
            HttpSession session, RedirectAttributes redirectAttributes) {
        String jwt = AdminSession.token(session);
        if (jwt != null && TABS.contains(status)) {
            try {
                backendClient.setInvitationPaymentStatus(jwt, id, status);
                redirectAttributes.addFlashAttribute("done", switch (status) {
                    case "VERIFIED" -> "Payment verified. The invitation stays live as paid.";
                    case "HELD" -> "Invitation put on hold. Its public page is hidden until you verify it.";
                    default -> "Moved back to \"To check\".";
                });
            } catch (BackendApiException e) {
                redirectAttributes.addFlashAttribute("failed", "Could not change it: " + e.getMessage());
            }
        }
        return "redirect:/admin/invitation-payments?status=" + (TABS.contains(tab) ? tab : "SUBMITTED");
    }
}
