package com.web.eventsrus.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CountryGateFilterTest {

    private final CountryGateFilter filter = new CountryGateFilter(true, "PH");

    private MockHttpServletResponse call(String method, String path, String country, String ua, String intent) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest(method, path);
        if (country != null) req.addHeader("CF-IPCountry", country);
        if (ua != null) req.addHeader("User-Agent", ua);
        if (intent != null) req.setParameter("intent", intent);
        MockHttpServletResponse res = new MockHttpServletResponse();
        FilterChain chain = new MockFilterChain();
        filter.doFilter(req, res, chain);
        return res;
    }

    @Test
    void foreignVisitorIsSentToInvitationOnMarketplacePages() throws Exception {
        for (String p : new String[] {"/vendor", "/vendor/", "/vendor/dashboard", "/planner/", "/supplier/", "/partner/join"}) {
            assertEquals("/invitation", call("GET", p, "US", "Mozilla", null).getRedirectedUrl(), p);
        }
    }

    @Test
    void foreignSignInAndPostsAreForbidden() throws Exception {
        assertEquals(403, call("POST", "/login/google", "US", "Mozilla", "vendor").getStatus());
        assertEquals(403, call("POST", "/login/google", "SG", "Mozilla", "planner").getStatus());
        assertEquals(403, call("POST", "/vendor/bookings", "US", "Mozilla", null).getStatus());
    }

    @Test
    void invitationsPhilippinesUnknownCountryAndCrawlersAreLetThrough() throws Exception {
        assertNull(call("POST", "/login/google", "US", "Mozilla", "invitation").getRedirectedUrl());
        assertEquals(200, call("POST", "/login/google", "US", "Mozilla", "invitation").getStatus());
        assertEquals(200, call("GET", "/invitation/new", "US", "Mozilla", null).getStatus());
        assertEquals(200, call("GET", "/admin/login", "US", "Mozilla", null).getStatus());
        assertEquals(200, call("GET", "/vendor/", "PH", "Mozilla", null).getStatus());
        assertEquals(200, call("GET", "/vendor/", null, "Mozilla", null).getStatus());
        assertEquals(200, call("GET", "/vendor/", "XX", "Mozilla", null).getStatus());
        assertEquals(200, call("GET", "/vendor/", "US", "Mozilla/5.0 (compatible; Googlebot/2.1)", null).getStatus());
    }
}
