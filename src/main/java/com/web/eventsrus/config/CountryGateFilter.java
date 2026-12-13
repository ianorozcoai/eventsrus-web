package com.web.eventsrus.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Hard block: the supplier and planner side (/vendor, /planner, /supplier, /partner and the Google sign-in for those)
 * is for the Philippines only. Visitors from other countries go to /invitation (pages) or get 403 (everything else).
 * The country comes from Cloudflare's CF-IPCountry header, which only exists once the domain is proxied by Cloudflare.
 * No header (or "XX" = unknown) means we cannot tell, so the visitor is let through.
 * shortcut: trusts the header as sent, so until the Cloudflare proxy is on (and the server only accepts Cloudflare traffic) a
 * technical visitor can fake it; upgrade by locking Caddy to Cloudflare IP ranges.
 */
@Component
public class CountryGateFilter extends OncePerRequestFilter {

    private static final List<String> BLOCKED_PREFIXES = List.of("/vendor", "/planner", "/supplier", "/partner");
    private static final Pattern CRAWLER = Pattern.compile(
            "bot|crawl|spider|slurp|preview|facebookexternalhit|whatsapp|viber|lighthouse", Pattern.CASE_INSENSITIVE);

    private final boolean enabled;
    private final List<String> allowed;

    public CountryGateFilter(@Value("${geo.block-enabled:true}") boolean enabled,
                             @Value("${geo.allowed-countries:PH}") String allowed) {
        this.enabled = enabled;
        this.allowed = Arrays.stream(allowed.split(",")).map(String::trim).map(String::toUpperCase).toList();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        if (enabled && isMarketplaceRequest(req) && isForeign(req.getHeader("CF-IPCountry"))
                && !CRAWLER.matcher(String.valueOf(req.getHeader("User-Agent"))).find()) {
            res.setHeader("Cache-Control", "no-store");
            if ("GET".equals(req.getMethod()) || "HEAD".equals(req.getMethod())) {
                res.sendRedirect("/invitation");
            } else {
                res.sendError(HttpServletResponse.SC_FORBIDDEN, "EventsRUs suppliers and planners are in the Philippines only.");
            }
            return;
        }
        chain.doFilter(req, res);
    }

    private boolean isForeign(String country) {
        if (country == null || country.isBlank() || "XX".equalsIgnoreCase(country)) {
            return false;
        }
        return !allowed.contains(country.trim().toUpperCase());
    }

    private boolean isMarketplaceRequest(HttpServletRequest req) {
        String path = req.getRequestURI();
        if (BLOCKED_PREFIXES.stream().anyMatch(p -> path.equals(p) || path.startsWith(p + "/"))) {
            return true;
        }
        if ("/login/google".equals(path)) {
            String intent = req.getParameter("intent");
            return "vendor".equals(intent) || "planner".equals(intent);
        }
        return false;
    }
}
