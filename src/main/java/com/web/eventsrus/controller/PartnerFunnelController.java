package com.web.eventsrus.controller;

import com.web.eventsrus.backend.WebSession;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The 3-page supplier recruitment funnel that Ian sends as one link: /partner/ (hook) -> /partner/opportunity
 * -> /partner/join (register on the website or download the app). The pages are public and indexable.
 * They remember ?ref= like /vendor/ does, but NOT ?promo=: a channel tag such as ?promo=YT-LINK used to land in
 * the onboarding Promo Code box and the backend rejects unknown codes, which blocked registration. Offer v3
 * needs no code. ?src= is only logged so channels can be counted.
 */
@Controller
public class PartnerFunnelController {

    private static final Logger log = LoggerFactory.getLogger(PartnerFunnelController.class);

    @Value("${google.oauth.client-id}")
    private String googleClientId;

    @GetMapping({"/partner", "/partner/"})
    public String hook(@RequestParam(required = false) String ref, @RequestParam(required = false) String src,
            HttpSession session) {
        remember(session, ref, src, "hook");
        return "partner/hook";
    }

    @GetMapping({"/partner/opportunity", "/partner/opportunity/"})
    public String opportunity(@RequestParam(required = false) String ref, @RequestParam(required = false) String src,
            HttpSession session) {
        remember(session, ref, src, "opportunity");
        return "partner/opportunity";
    }

    @GetMapping({"/partner/join", "/partner/join/"})
    public String join(@RequestParam(required = false) String ref, @RequestParam(required = false) String src,
            HttpSession session, Model model) {
        remember(session, ref, src, "join");
        // Feeds the sign-in pop-up (same one /vendor/ opens).
        model.addAttribute("googleClientId", googleClientId);
        model.addAttribute("intent", "vendor");
        return "partner/join";
    }

    private static void remember(HttpSession session, String ref, String src, String page) {
        WebSession.stashReferralCodeIfAbsent(session, ref);
        if (src != null && !src.isBlank()) {
            // Letters, digits, dash, underscore only, so a crafted value cannot forge log lines.
            String clean = src.replaceAll("[^A-Za-z0-9_-]", "");
            log.info("partner funnel page={} src={}", page, clean.substring(0, Math.min(clean.length(), 30)));
        }
    }
}
