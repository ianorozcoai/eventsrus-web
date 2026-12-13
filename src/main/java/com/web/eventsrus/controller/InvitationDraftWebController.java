package com.web.eventsrus.controller;

import com.web.eventsrus.backend.BackendApiException;
import com.web.eventsrus.backend.BackendClient;
import com.web.eventsrus.backend.WebSession;
import jakarta.servlet.http.HttpSession;
import java.util.Map;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** JSON used by the invitation wizard and dashboard to save work on the signed-in account (Google session). */
@RestController
@RequiredArgsConstructor
public class InvitationDraftWebController {

    private final BackendClient backend;

    @GetMapping("/invitation-drafts/me")
    public Map<String, Boolean> me(HttpSession session) {
        return Map.of("signedIn", WebSession.isLoggedIn(session));
    }

    @GetMapping("/invitation-drafts")
    public ResponseEntity<?> list(HttpSession session) {
        return run(session, () -> backend.listInvitationDrafts(WebSession.token(session)));
    }

    @GetMapping("/invitation-drafts/{id}")
    public ResponseEntity<?> get(@PathVariable Long id, HttpSession session) {
        return run(session, () -> backend.getInvitationDraft(WebSession.token(session), id));
    }

    @PostMapping("/invitation-drafts")
    public ResponseEntity<?> create(@RequestBody Map<String, Object> body, HttpSession session) {
        return run(session, () -> backend.saveInvitationDraft(WebSession.token(session), null, body));
    }

    @PutMapping("/invitation-drafts/{id}")
    public ResponseEntity<?> update(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpSession session) {
        return run(session, () -> backend.saveInvitationDraft(WebSession.token(session), id, body));
    }

    @DeleteMapping("/invitation-drafts/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id, HttpSession session) {
        return run(session, () -> {
            backend.deleteInvitationDraft(WebSession.token(session), id);
            return Map.of("ok", true);
        });
    }

    private ResponseEntity<?> run(HttpSession session, Supplier<Object> call) {
        if (!WebSession.isLoggedIn(session)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please sign in"));
        }
        try {
            return ResponseEntity.ok(call.get());
        } catch (BackendApiException e) {
            int status = e.getStatus() == 401 || e.getStatus() == 403 ? 401 : (e.getStatus() >= 400 ? e.getStatus() : 400);
            return ResponseEntity.status(status).body(Map.of("message", String.valueOf(e.getMessage())));
        }
    }
}
