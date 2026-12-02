package com.web.eventsrus.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.web.eventsrus.backend.WebSession;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** The 3 funnel pages must load; ?ref= survives them, but a ?promo= channel tag must never reach the onboarding form. */
class PartnerFunnelControllerTest {

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new PartnerFunnelController())
            .setViewResolvers((viewName, locale) -> (model, request, response) -> { })
            .build();

    @Test
    void allThreePagesLoad() throws Exception {
        mvc.perform(get("/partner/")).andExpect(status().isOk()).andExpect(view().name("partner/hook"));
        mvc.perform(get("/partner/opportunity")).andExpect(status().isOk()).andExpect(view().name("partner/opportunity"));
        mvc.perform(get("/partner/join")).andExpect(status().isOk()).andExpect(view().name("partner/join"));
    }

    @Test
    void refIsRememberedFromAnyPage() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mvc.perform(get("/partner/").param("ref", "ABC123").session(session));
        mvc.perform(get("/partner/join").session(session));

        assertThat(WebSession.referralCode(session)).isEqualTo("ABC123");
    }

    @Test
    void aPromoChannelTagIsNotKeptSoRegistrationIsNotBlocked() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mvc.perform(get("/partner/").param("promo", "YT-LINK").param("src", "yt").session(session))
                .andExpect(status().isOk());

        assertThat(WebSession.promoCode(session)).isNull();
    }
}
