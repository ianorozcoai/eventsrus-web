package com.web.eventsrus.backend;

import com.web.eventsrus.model.AdminPlannerSummary;
import com.web.eventsrus.model.BusinessType;
import com.web.eventsrus.model.CategoryRecommendation;
import com.web.eventsrus.model.CoordinatorHistory;
import com.web.eventsrus.model.CoordinatorQuestion;
import com.web.eventsrus.model.EventType;
import com.web.eventsrus.model.PlannerChecklistItem;
import com.web.eventsrus.model.PlannerEvent;
import com.web.eventsrus.model.PlannerVendorSuggestion;
import com.web.eventsrus.model.PlannerEventSummary;
import com.web.eventsrus.model.SupportTicket;
import com.web.eventsrus.model.GalleryPhotoLimitItem;
import com.web.eventsrus.model.GoogleCalendarStatusItem;
import com.web.eventsrus.model.SupportTicketMessage;
import com.web.eventsrus.model.VendorBooking;
import com.web.eventsrus.model.VendorCalendarEntry;
import com.web.eventsrus.model.VendorConversation;
import com.web.eventsrus.model.VendorConversationMessage;
import com.web.eventsrus.model.VendorDashboard;
import com.web.eventsrus.model.VendorLead;
import com.web.eventsrus.model.VendorLegalDocumentForm;
import com.web.eventsrus.model.VendorLegalDocumentItem;
import com.web.eventsrus.model.VendorPackageForm;
import com.web.eventsrus.model.VendorImageTagItem;
import com.web.eventsrus.model.VendorPackageGroupItem;
import com.web.eventsrus.model.VendorPackageImageItem;
import com.web.eventsrus.model.VendorSocialMediaLinkItem;
import com.web.eventsrus.model.SocialMediaPlatform;
import com.web.eventsrus.model.VendorTaggedImageItem;
import com.web.eventsrus.model.PlannerProfileForm;
import com.web.eventsrus.model.VendorPackageItem;
import com.web.eventsrus.model.VendorPaymentMethodForm;
import com.web.eventsrus.model.VendorPaymentMethodItem;
import com.web.eventsrus.model.VendorPublicProfile;
import com.web.eventsrus.model.VendorQuotation;
import com.web.eventsrus.model.Notification;
import com.web.eventsrus.model.VendorReview;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

/**
 * The one place eventsrus-web talks to the real eventsrus-backend. Every
 * method takes the caller's JWT explicitly rather than reading it from a
 * session itself, so this class has no web-layer concerns (HttpSession,
 * cookies) at all. Response types are mostly the SAME model records the app
 * used for stub data (VendorLead, VendorBooking, ...) - they were already
 * built to mirror the real backend DTOs field-for-field, so Jackson
 * deserializes the real JSON into them directly with no separate `Backend*`
 * wrapper needed. A few stub-only fields those records carry (e.g.
 * VendorQuotation.quotedAmount, VendorCalendarEntry.endDatetime) simply come
 * back null from the real backend - harmless, see the individual template
 * comments for where that's handled.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BackendClient {

    private final RestClient backendRestClient;
    private final ObjectMapper objectMapper;

    public BackendAuthResponse loginWithGoogle(String googleIdToken, String intent) {
        return backendRestClient.post()
                .uri("/api/v1/auth/google")
                .body(Map.of("idToken", googleIdToken, "intent", intent))
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .body(BackendAuthResponse.class);
    }

    public BackendSubscriptionStatus getSubscriptionStatus(String jwt) {
        return get("/api/v1/vendors/me/subscription", jwt, BackendSubscriptionStatus.class);
    }

    public List<BackendBillingHistoryEntry> getBillingHistory(String jwt) {
        return get("/api/v1/vendors/me/subscription/history", jwt, new ParameterizedTypeReference<List<BackendBillingHistoryEntry>>() {});
    }

    public BackendCreateSubscriptionResponse createSubscription(String jwt, String plan, String billingCycle) {
        return postJson("/api/v1/vendors/me/subscription", jwt, Map.of("plan", plan, "billingCycle", billingCycle),
                BackendCreateSubscriptionResponse.class);
    }

    public BackendSubscriptionStatus confirmSubscription(String jwt, Long vendorSubscriptionId) {
        return get("/api/v1/vendors/me/subscription/confirm?vendorSubscriptionId=" + vendorSubscriptionId, jwt,
                BackendSubscriptionStatus.class);
    }

    /** Records a subscription PayPal's JS SDK Smart Buttons already created client-side - see fragments/common.html :: proPlanPickerForm's onApprove. */
    public BackendSubscriptionStatus recordApprovedSubscription(String jwt, String paypalSubscriptionId) {
        return postJson("/api/v1/vendors/me/subscription/paypal-approve", jwt,
                Map.of("paypalSubscriptionId", paypalSubscriptionId), BackendSubscriptionStatus.class);
    }

    /** "Upload Payment Screenshot" on the GCash popup - see fragments/common.html :: gcashPaymentModal. */
    public BackendSubscriptionStatus submitGcashPayment(
            String jwt, String billingCycle, MultipartFile screenshot, String vendorRemarks) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("billingCycle", billingCycle);
        addFileIfPresent(body, "screenshot", screenshot);
        addIfPresent(body, "vendorRemarks", vendorRemarks);
        return postMultipart("/api/v1/vendors/me/subscription/gcash-payment", jwt, body, BackendSubscriptionStatus.class);
    }

    /** Answering the one-time sign-up welcome - see fragments/common.html :: trialWelcomeModal. */
    public void markTrialWelcomeShown(String jwt) {
        backendRestClient.post()
                .uri("/api/v1/vendors/me/subscription/trial-welcome-shown")
                .header("Authorization", "Bearer " + jwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .toBodilessEntity();
    }

    /** "Got it" on the one-time Welcome to PRO popup - see fragments/common.html :: proWelcomeModal. */
    public void markProWelcomeShown(String jwt) {
        backendRestClient.post()
                .uri("/api/v1/vendors/me/subscription/welcome-shown")
                .header("Authorization", "Bearer " + jwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .toBodilessEntity();
    }

    /**
     * PATCH /api/v1/users/me/vendor - the real vendor onboarding submission.
     * Field-for-field port of eventsrus-ui's vendor_api.dart#becomeVendor
     * (the one other real caller of this endpoint): same scalar fields, same
     * parallel-indexed legalDocumentFiles/Types/Labels arrays. Idempotent on
     * the backend - safe to call again for an already-VENDOR user (it just
     * upserts their existing profile), so no "already a vendor" guard here.
     * Returns a freshly-issued token/role, exactly like login - the caller
     * must WebSession.store(...) the result since role may have just become
     * VENDOR.
     */
    public BackendAuthResponse becomeVendor(
            String jwt,
            com.web.eventsrus.model.VendorOnboardingForm form,
            MultipartFile logo,
            MultipartFile idCard,
            MultipartFile selfie,
            List<MultipartFile> legalDocumentFiles,
            List<String> legalDocumentTypes,
            List<String> legalDocumentLabels) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        addIfPresent(body, "businessName", form.getBusinessName());
        if (form.getBusinessTypes() != null) {
            form.getBusinessTypes().forEach(type -> body.add("businessTypes", type.name()));
        }
        addIfPresent(body, "ownerName", form.getOwnerName());
        addIfPresent(body, "description", form.getDescription());
        addIfPresent(body, "contactEmail", form.getContactEmail());
        addIfPresent(body, "phoneNumber", form.getPhoneNumber());
        addIfPresent(body, "facebookPageUrl", form.getFacebookPageUrl());
        addIfPresent(body, "addressLine1", form.getAddressLine1());
        addIfPresent(body, "addressLine2", form.getAddressLine2());
        addIfPresent(body, "city", form.getCity());
        addIfPresent(body, "state", form.getState());
        addIfPresent(body, "postalCode", form.getPostalCode());
        addIfPresent(body, "country", form.getCountry());
        if (form.getOperatingAreas() != null) {
            form.getOperatingAreas().forEach(area -> body.add("operatingAreas", area));
        }
        if (form.getCateredEventTypes() != null) {
            form.getCateredEventTypes().forEach(type -> body.add("cateredEventTypes", type.name()));
        }
        body.add("acceptedTerms", String.valueOf(form.isAcceptedTerms()));
        addIfPresent(body, "recaptchaToken", form.getRecaptchaToken());
        addIfPresent(body, "referralCode", form.getReferralCode());
        addIfPresent(body, "promoCode", form.getPromoCode());
        addFileIfPresent(body, "logo", logo);
        addFileIfPresent(body, "idCard", idCard);
        addFileIfPresent(body, "selfie", selfie);
        if (legalDocumentFiles != null) {
            for (int i = 0; i < legalDocumentFiles.size(); i++) {
                MultipartFile file = legalDocumentFiles.get(i);
                if (file == null || file.isEmpty()) {
                    continue;
                }
                body.add("legalDocumentFiles", file.getResource());
                body.add("legalDocumentTypes",
                        legalDocumentTypes != null && i < legalDocumentTypes.size() ? legalDocumentTypes.get(i) : "OTHER");
                body.add("legalDocumentLabels",
                        legalDocumentLabels != null && i < legalDocumentLabels.size() ? legalDocumentLabels.get(i) : "");
            }
        }

        return backendRestClient.patch()
                .uri("/api/v1/users/me/vendor")
                .header("Authorization", "Bearer " + jwt)
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .body(BackendAuthResponse.class);
    }

    public BackendReferralOverview getReferralOverview(String jwt) {
        return get("/api/v1/vendors/me/referrals", jwt, BackendReferralOverview.class);
    }

    // --- Dashboard ---

    public VendorDashboard getDashboard(String jwt) {
        return get("/api/v1/vendors/me/dashboard", jwt, VendorDashboard.class);
    }

    // Fired by VendorController when it renders the vendor's own Quotations/
    // Bookings pages - the "seen it" moment for the sidebar nav badges (see
    // backend BadgeService). Deliberately not a side effect of
    // getQuotations()/getBookings() below, since other pages (e.g. Messages'
    // "does this event already have a quotation?" check) call those too, in
    // passing, and must never silently clear a badge nobody actually looked at.
    public void markVendorQuotationsSeen(String jwt) {
        backendRestClient.put()
                .uri("/api/v1/vendors/me/quotations/mark-seen")
                .header("Authorization", "Bearer " + jwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .toBodilessEntity();
    }

    public void markVendorBookingsSeen(String jwt) {
        backendRestClient.put()
                .uri("/api/v1/vendors/me/bookings/mark-seen")
                .header("Authorization", "Bearer " + jwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .toBodilessEntity();
    }

    // --- Leads ---

    public List<VendorLead> getLeads(String jwt) {
        return get("/api/v1/vendors/me/leads", jwt, new ParameterizedTypeReference<List<VendorLead>>() {});
    }

    // --- Bookings ---

    public List<VendorBooking> getBookings(String jwt) {
        return get("/api/v1/vendors/me/bookings", jwt, new ParameterizedTypeReference<List<VendorBooking>>() {});
    }

    public VendorBooking acknowledgeBookingPayment(String jwt, Long bookingId, MultipartFile invoice) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        addFileIfPresent(body, "invoice", invoice);
        return postMultipart("/api/v1/bookings/" + bookingId + "/acknowledge-payment", jwt, body, VendorBooking.class);
    }

    public VendorBooking rejectBookingPayment(String jwt, Long bookingId, String reason) {
        return putJson("/api/v1/bookings/" + bookingId + "/reject-payment", jwt, Map.of("reason", reason), VendorBooking.class);
    }

    public VendorBooking cancelBooking(String jwt, Long bookingId, String reason) {
        return putJson("/api/v1/bookings/" + bookingId + "/cancel", jwt, Map.of("reason", reason), VendorBooking.class);
    }

    public List<VendorBooking> getPlannerBookings(String jwt) {
        return get("/api/v1/planners/me/bookings", jwt, new ParameterizedTypeReference<List<VendorBooking>>() {});
    }

    public VendorBooking bookFromQuotation(
            String jwt, Long quotationId, java.math.BigDecimal price, Instant eventDatetime, String agreementDetails) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("price", price);
        body.put("eventDatetime", eventDatetime);
        body.put("agreementDetails", agreementDetails);
        return postJson("/api/v1/quotations/" + quotationId + "/book", jwt, body, VendorBooking.class);
    }

    public VendorBooking submitPaymentScreenshot(String jwt, Long bookingId, MultipartFile screenshot) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        addFileIfPresent(body, "screenshot", screenshot);
        return postMultipart("/api/v1/bookings/" + bookingId + "/payment-screenshot", jwt, body, VendorBooking.class);
    }

    // --- Conversations / messages ---

    public List<VendorConversation> getConversations(String jwt) {
        return get("/api/v1/conversations", jwt, new ParameterizedTypeReference<List<VendorConversation>>() {});
    }

    public List<VendorConversationMessage> getConversationMessages(String jwt, Long conversationId) {
        return get("/api/v1/conversations/" + conversationId + "/messages", jwt,
                new ParameterizedTypeReference<List<VendorConversationMessage>>() {});
    }

    /**
     * Multipart now (not postJson) since an optional image attachment can't
     * ride inside a JSON body - hits ConversationController#sendMessageWithAttachment,
     * the web-specific sibling of the JSON endpoint eventsrus-ui (Flutter) still uses.
     */
    public VendorConversationMessage replyToConversation(
            String jwt, Long conversationId, String message, MultipartFile attachment) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        addIfPresent(body, "message", message);
        addFileIfPresent(body, "attachment", attachment);
        return postMultipart("/api/v1/conversations/" + conversationId + "/messages", jwt, body,
                VendorConversationMessage.class);
    }

    /** Vendor-initiated first contact to a lead who's only browsed the storefront so far. */
    public VendorConversationMessage sendVendorMessage(
            String jwt, Long eventId, String message, MultipartFile attachment) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        addIfPresent(body, "message", message);
        addFileIfPresent(body, "attachment", attachment);
        return postMultipart("/api/v1/events/" + eventId + "/vendor-messages", jwt, body, VendorConversationMessage.class);
    }

    // --- Quotations ---

    public List<VendorQuotation> getQuotations(String jwt) {
        return get("/api/v1/vendors/me/quotations", jwt, new ParameterizedTypeReference<List<VendorQuotation>>() {});
    }

    public List<VendorQuotation> getPlannerQuotations(String jwt) {
        return get("/api/v1/planners/me/quotations", jwt, new ParameterizedTypeReference<List<VendorQuotation>>() {});
    }

    /** The vendor's side of the exchange - uploading a PDF quote is what moves the quotation to QUOTE_SENT/REVISION_SENT. */
    public VendorQuotation respondToQuotation(
            String jwt, Long quotationId, MultipartFile pdf, String message, BigDecimal quotedAmount,
            List<MultipartFile> images) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        addFileIfPresent(body, "pdf", pdf);
        addIfPresent(body, "message", message);
        body.add("quotedAmount", quotedAmount.toString());
        if (images != null) {
            images.stream().filter(file -> file != null && !file.isEmpty())
                    .forEach(file -> body.add("images", file.getResource()));
        }
        return postMultipart("/api/v1/vendors/me/quotations/" + quotationId + "/respond", jwt, body, VendorQuotation.class);
    }

    /** The full negotiation-to-booking timeline for one quotation - every version of every back-and-forth, not just the latest. */
    public List<BackendQuotationHistoryEntry> getQuotationHistory(String jwt, Long quotationId) {
        return get("/api/v1/quotations/" + quotationId + "/history", jwt,
                new ParameterizedTypeReference<List<BackendQuotationHistoryEntry>>() {});
    }

    /**
     * A free-standing image/PDF either side can send at any time, with no
     * status change (see backend QuotationService#addAttachment) - void,
     * since it doesn't affect the quotation itself, just its history.
     */
    public void sendQuotationAttachment(String jwt, Long quotationId, MultipartFile file, String message) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", file.getResource());
        addIfPresent(body, "message", message);
        postMultipartBodiless("/api/v1/quotations/" + quotationId + "/attachments", jwt, body);
    }

    public VendorQuotation declineQuotation(String jwt, Long quotationId) {
        return backendRestClient.put()
                .uri("/api/v1/quotations/" + quotationId + "/decline")
                .header("Authorization", "Bearer " + jwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .body(VendorQuotation.class);
    }

    /**
     * Multipart now (not postJson) since an optional set of images can't
     * ride inside a JSON body - eventsrus-ui (Flutter) has no caller for
     * this endpoint at all, so it was safe to convert outright rather than
     * add a JSON+multipart sibling pair (see QuotationController#revise).
     */
    public VendorQuotation reviseQuotation(
            String jwt, Long quotationId, LocalDate targetDate, String message, List<Long> packageIds,
            List<MultipartFile> images) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        if (targetDate != null) {
            body.add("targetDate", targetDate.toString());
        }
        addIfPresent(body, "message", message);
        if (packageIds != null) {
            packageIds.forEach(id -> body.add("packageIds", id));
        }
        if (images != null) {
            images.stream()
                    .filter(file -> file != null && !file.isEmpty())
                    .forEach(file -> body.add("images", file.getResource()));
        }
        return postMultipart("/api/v1/quotations/" + quotationId + "/revise", jwt, body, VendorQuotation.class);
    }

    /**
     * Planner accepts a QUOTE_SENT/REVISION_SENT quote - screenshot is
     * optional (same combined UX the old "Book This" modal had). See
     * backend QuotationService#acceptQuote for the auto-resolve-to-
     * PENDING_DEPOSIT-or-PAYMENT_REVIEW behavior.
     */
    public VendorQuotation acceptQuote(
            String jwt, Long quotationId, Integer acceptedVersion, String message, MultipartFile screenshot) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        if (acceptedVersion != null) {
            body.add("acceptedVersion", acceptedVersion);
        }
        addIfPresent(body, "message", message);
        addFileIfPresent(body, "screenshot", screenshot);
        return postMultipart("/api/v1/quotations/" + quotationId + "/accept", jwt, body, VendorQuotation.class);
    }

    /** Standalone upload - for a planner who accepted without a screenshot and comes back once ready to pay, or resubmitting after a rejection. */
    public VendorQuotation submitQuotationPaymentScreenshot(String jwt, Long quotationId, MultipartFile screenshot) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        addFileIfPresent(body, "screenshot", screenshot);
        return postMultipart("/api/v1/quotations/" + quotationId + "/payment-screenshot", jwt, body, VendorQuotation.class);
    }

    public VendorQuotation rejectQuotationPayment(String jwt, Long quotationId, String reason) {
        return postJson("/api/v1/quotations/" + quotationId + "/reject-payment", jwt, Map.of("reason", reason),
                VendorQuotation.class);
    }

    /** Vendor verifies the payment and confirms the booking - creates the actual Booking (see backend QuotationService#acceptBooking). */
    public VendorQuotation acceptBooking(
            String jwt, Long quotationId, String confirmationMessage, String paymentType, MultipartFile invoice) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        addIfPresent(body, "confirmationMessage", confirmationMessage);
        addIfPresent(body, "paymentType", paymentType);
        addFileIfPresent(body, "invoice", invoice);
        return postMultipart("/api/v1/quotations/" + quotationId + "/accept-booking", jwt, body, VendorQuotation.class);
    }

    /** A vendor starting a brand-new quote directly from a chat thread - see backend QuotationService#createFromChat. */
    public VendorQuotation createQuoteFromChat(
            String jwt, Long eventId, LocalDate targetDate, String message, List<Long> packageIds, MultipartFile pdf,
            BigDecimal quotedAmount, List<MultipartFile> images) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        if (targetDate != null) {
            body.add("targetDate", targetDate.toString());
        }
        addIfPresent(body, "message", message);
        if (packageIds != null) {
            packageIds.forEach(id -> body.add("packageIds", id));
        }
        addFileIfPresent(body, "pdf", pdf);
        body.add("quotedAmount", quotedAmount.toString());
        if (images != null) {
            images.stream().filter(file -> file != null && !file.isEmpty())
                    .forEach(file -> body.add("images", file.getResource()));
        }
        return postMultipart("/api/v1/events/" + eventId + "/vendor-quotations", jwt, body, VendorQuotation.class);
    }

    // --- Events (planner) ---

    public PlannerEvent createEvent(
            String jwt, String name, EventType eventType, LocalDate eventDate, String location, String description,
            java.math.BigDecimal budget, Integer guestCount) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        body.put("eventType", eventType != null ? eventType.name() : null);
        body.put("eventDate", eventDate);
        body.put("location", location);
        body.put("description", description);
        body.put("budget", budget);
        body.put("guestCount", guestCount);
        return postJson("/api/v1/events", jwt, body, PlannerEvent.class);
    }

    /** Essential/optional category matrix for an event type - no event needs to exist yet (see RecommendationController on the backend). */
    public CategoryRecommendation getRecommendations(String jwt, EventType eventType) {
        return get("/api/v1/recommendations?eventType=" + eventType.name(), jwt, CategoryRecommendation.class);
    }

    public List<PlannerEventSummary> listEvents(String jwt) {
        return get("/api/v1/events", jwt, new ParameterizedTypeReference<List<PlannerEventSummary>>() {});
    }

    public PlannerEvent getEvent(String jwt, Long eventId) {
        return get("/api/v1/events/" + eventId, jwt, PlannerEvent.class);
    }

    /** Names the event and marks it saved - splits out from createEvent since the real CreateEventRequest has no name field. */
    /** Sets/changes date and/or location after creation - the only way to supply these once past the initial intake form. */
    public PlannerEvent updateEventDetails(String jwt, Long eventId, LocalDate eventDate, String location) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("eventDate", eventDate);
        body.put("location", location);
        return putJson("/api/v1/events/" + eventId + "/details", jwt, body, PlannerEvent.class);
    }

    public PlannerEvent saveEvent(String jwt, Long eventId, String name) {
        return putJson("/api/v1/events/" + eventId + "/save", jwt, Map.of("name", name), PlannerEvent.class);
    }

    /** Bookmarks (or un-bookmarks) a specific supplier for an event, addressed by vendorUserId - see VendorController#toggleBookmark. */
    public PlannerEvent setVendorBookmark(
            String jwt, Long eventId, Long vendorUserId, boolean bookmarked, BusinessType category) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("bookmarked", bookmarked);
        body.put("category", category == null ? null : category.name());
        return putJson("/api/v1/events/" + eventId + "/bookmarks/" + vendorUserId, jwt, body, PlannerEvent.class);
    }

    /** Opts a suggested category in/out of active browsing, with an optional per-category budget earmark. */
    public PlannerEvent setSupplierTypeSelection(
            String jwt, Long eventId, BusinessType vendorType, boolean selected, java.math.BigDecimal budget) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("selected", selected);
        body.put("budget", budget);
        return putJson(
                "/api/v1/events/" + eventId + "/supplier-types/" + vendorType.name(), jwt, body, PlannerEvent.class);
    }

    /**
     * Removes a category from Search Result outright, deleting its
     * checklist items too - see EventService#removeCategorySelection on
     * the backend for why this is distinct from #setSupplierTypeSelection.
     */
    public void removeCategorySelection(String jwt, Long eventId, BusinessType vendorType) {
        delete("/api/v1/events/" + eventId + "/supplier-types/" + vendorType.name(), jwt);
    }

    public PlannerChecklistItem addChecklistItem(String jwt, Long eventId, String label) {
        return postJson(
                "/api/v1/events/" + eventId + "/checklist", jwt, Map.of("label", label), PlannerChecklistItem.class);
    }

    /** status is one of the backend's ChecklistStatus names (TODO/DONE/DISMISSED) - passed through as-is, not re-interpreted here. */
    public PlannerChecklistItem updateChecklistItemStatus(String jwt, Long eventId, Long itemId, String status) {
        return putJson(
                "/api/v1/events/" + eventId + "/checklist/" + itemId, jwt,
                Map.of("status", status), PlannerChecklistItem.class);
    }

    /**
     * Deliberate name search for a specific vendor the planner already has
     * in mind - distinct from getEvent's AI-generated suggestions, which
     * only ever surface vendors the matching algorithm picked for that
     * event's category/location/date. See VendorSearchService#searchVendors
     * on the backend.
     */
    public List<PlannerVendorSuggestion> searchVendors(String jwt, String query, BusinessType businessType) {
        String uri = "/api/v1/vendors/search?query="
                + java.net.URLEncoder.encode(query, java.nio.charset.StandardCharsets.UTF_8)
                + (businessType != null ? "&businessType=" + businessType.name() : "");
        return get(uri, jwt, new ParameterizedTypeReference<List<PlannerVendorSuggestion>>() {});
    }

    // --- Event tab badges (planner's per-event Quotations/Bookings tabs -
    // see backend BadgeService) ---

    public long getUnseenQuotationsCountForEvent(String jwt, Long eventId) {
        Map<String, Long> body = get("/api/v1/events/" + eventId + "/quotations/unseen-count", jwt,
                new ParameterizedTypeReference<Map<String, Long>>() {});
        return body.getOrDefault("count", 0L);
    }

    public long getUnseenBookingsCountForEvent(String jwt, Long eventId) {
        Map<String, Long> body = get("/api/v1/events/" + eventId + "/bookings/unseen-count", jwt,
                new ParameterizedTypeReference<Map<String, Long>>() {});
        return body.getOrDefault("count", 0L);
    }

    public void markEventQuotationsSeen(String jwt, Long eventId) {
        backendRestClient.put()
                .uri("/api/v1/events/" + eventId + "/quotations/mark-seen")
                .header("Authorization", "Bearer " + jwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .toBodilessEntity();
    }

    public void markEventBookingsSeen(String jwt, Long eventId) {
        backendRestClient.put()
                .uri("/api/v1/events/" + eventId + "/bookings/mark-seen")
                .header("Authorization", "Bearer " + jwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .toBodilessEntity();
    }

    // --- Calendar ---

    public List<VendorCalendarEntry> getCalendar(String jwt) {
        return get("/api/v1/vendors/me/calendar", jwt, new ParameterizedTypeReference<List<VendorCalendarEntry>>() {});
    }

    // --- Packages ---

    public List<VendorPackageItem> getPackages(String jwt) {
        return get("/api/v1/vendors/me/packages", jwt, new ParameterizedTypeReference<List<VendorPackageItem>>() {});
    }

    public VendorPackageItem addPackage(String jwt, VendorPackageForm form) {
        return postJson("/api/v1/vendors/me/packages", jwt, packageRequestBody(form), VendorPackageItem.class);
    }

    public VendorPackageItem updatePackage(String jwt, Long packageId, VendorPackageForm form) {
        return putJson("/api/v1/vendors/me/packages/" + packageId, jwt, packageRequestBody(form), VendorPackageItem.class);
    }

    private Map<String, Object> packageRequestBody(VendorPackageForm form) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", form.getName());
        body.put("description", form.getDescription());
        body.put("packageType", form.getPackageType() != null ? form.getPackageType().name() : null);
        body.put("pricingType", form.getPricingType() != null ? form.getPricingType().name() : null);
        body.put("price", form.getPrice());
        body.put("minPrice", form.getMinPrice());
        body.put("maxPrice", form.getMaxPrice());
        return body;
    }

    public VendorPackageImageItem addPackageImage(String jwt, Long packageId, MultipartFile image, String caption) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        addFileIfPresent(body, "image", image);
        addIfPresent(body, "caption", caption);
        return postMultipart("/api/v1/vendors/me/packages/" + packageId + "/images", jwt, body, VendorPackageImageItem.class);
    }

    public void deletePackageImage(String jwt, Long packageId, Long imageId) {
        delete("/api/v1/vendors/me/packages/" + packageId + "/images/" + imageId, jwt);
    }

    // --- Storefront gallery (standalone photos, not tied to a package) ---

    public List<VendorPackageImageItem> getGalleryPhotos(String jwt) {
        return get("/api/v1/vendors/me/gallery", jwt, new ParameterizedTypeReference<List<VendorPackageImageItem>>() {});
    }

    public VendorPackageImageItem addGalleryPhoto(String jwt, MultipartFile image, String caption) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        addFileIfPresent(body, "image", image);
        addIfPresent(body, "caption", caption);
        return postMultipart("/api/v1/vendors/me/gallery", jwt, body, VendorPackageImageItem.class);
    }

    public void deleteGalleryPhoto(String jwt, Long photoId) {
        delete("/api/v1/vendors/me/gallery/" + photoId, jwt);
    }

    public void setGalleryPhotoTags(String jwt, Long photoId, List<Long> tagIds) {
        putJsonBodiless("/api/v1/vendors/me/gallery/" + photoId + "/tags", jwt, tagIds);
    }

    // --- Vendor image tags (vendor-defined labels on gallery/package photos) ---

    public List<VendorImageTagItem> getImageTags(String jwt) {
        return get("/api/v1/vendors/me/image-tags", jwt, new ParameterizedTypeReference<List<VendorImageTagItem>>() {});
    }

    public VendorImageTagItem createImageTag(String jwt, String name) {
        return postJson("/api/v1/vendors/me/image-tags", jwt, Map.of("name", name), VendorImageTagItem.class);
    }

    public void deleteImageTag(String jwt, Long tagId) {
        delete("/api/v1/vendors/me/image-tags/" + tagId, jwt);
    }

    /** Every image a vendor has - standalone gallery photos and every package's photos - for the Gallery Management page. */
    public List<VendorTaggedImageItem> getTaggableImages(String jwt) {
        return get("/api/v1/vendors/me/image-tags/images", jwt, new ParameterizedTypeReference<List<VendorTaggedImageItem>>() {});
    }

    public GalleryPhotoLimitItem getGalleryPhotoLimit(String jwt) {
        return get("/api/v1/vendors/me/gallery/limit", jwt, GalleryPhotoLimitItem.class);
    }

    // --- Vendor package groups (vendor-defined groupings on packages) ---

    public List<VendorPackageGroupItem> getPackageGroups(String jwt) {
        return get("/api/v1/vendors/me/package-groups", jwt, new ParameterizedTypeReference<List<VendorPackageGroupItem>>() {});
    }

    public VendorPackageGroupItem createPackageGroup(String jwt, String name) {
        return postJson("/api/v1/vendors/me/package-groups", jwt, Map.of("name", name), VendorPackageGroupItem.class);
    }

    public void deletePackageGroup(String jwt, Long groupId) {
        delete("/api/v1/vendors/me/package-groups/" + groupId, jwt);
    }

    public void setPackageGroups(String jwt, Long packageId, List<Long> groupIds) {
        putJsonBodiless("/api/v1/vendors/me/packages/" + packageId + "/groups", jwt, groupIds);
    }

    // --- Vendor social media links ---

    public List<VendorSocialMediaLinkItem> getSocialMediaLinks(String jwt) {
        return get("/api/v1/vendors/me/social-media-links", jwt, new ParameterizedTypeReference<List<VendorSocialMediaLinkItem>>() {});
    }

    public VendorSocialMediaLinkItem addSocialMediaLink(String jwt, SocialMediaPlatform platform, String url) {
        return postJson("/api/v1/vendors/me/social-media-links", jwt,
                Map.of("platform", platform.name(), "url", url), VendorSocialMediaLinkItem.class);
    }

    public void deleteSocialMediaLink(String jwt, Long linkId) {
        delete("/api/v1/vendors/me/social-media-links/" + linkId, jwt);
    }

    // --- Google Calendar sync (data layer only - the OAuth consent redirect
    // itself lives in GoogleCalendarOAuthController, not here) ---

    public GoogleCalendarStatusItem getGoogleCalendarStatus(String jwt) {
        return get("/api/v1/vendors/me/google-calendar", jwt, GoogleCalendarStatusItem.class);
    }

    public void saveGoogleCalendarConnection(String jwt, String refreshToken, String googleCalendarId) {
        putJsonBodiless("/api/v1/vendors/me/google-calendar", jwt,
                Map.of("refreshToken", refreshToken, "googleCalendarId", googleCalendarId));
    }

    public void disconnectGoogleCalendar(String jwt) {
        delete("/api/v1/vendors/me/google-calendar", jwt);
    }

    public void setPackageImageTags(String jwt, Long packageId, Long imageId, List<Long> tagIds) {
        putJsonBodiless("/api/v1/vendors/me/packages/" + packageId + "/images/" + imageId + "/tags", jwt, tagIds);
    }

    /** Discontinuing (active=false) hides the package from the storefront without deleting it - reactivating (active=true) brings it right back. */
    public VendorPackageItem setPackageActive(String jwt, Long packageId, boolean active) {
        return putJson("/api/v1/vendors/me/packages/" + packageId + "/active", jwt, Map.of("active", active), VendorPackageItem.class);
    }

    // --- Settings ---

    public BackendVendorSettingsResponse getSettings(String jwt) {
        return get("/api/v1/vendors/me/settings", jwt, BackendVendorSettingsResponse.class);
    }

    public BackendVendorSettingsResponse updateSettings(
            String jwt,
            com.web.eventsrus.model.VendorSettingsForm form,
            MultipartFile logo,
            MultipartFile idCard,
            MultipartFile selfie,
            MultipartFile cancellationPolicyFile,
            MultipartFile refundTermsFile) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        addIfPresent(body, "businessName", form.getBusinessName());
        addIfPresent(body, "description", form.getDescription());
        addIfPresent(body, "ownerName", form.getOwnerName());
        if (form.getBusinessTypes() != null) {
            form.getBusinessTypes().forEach(type -> body.add("businessTypes", type.name()));
        }
        addIfPresent(body, "contactEmail", form.getContactEmail());
        addIfPresent(body, "phoneNumber", form.getPhoneNumber());
        addIfPresent(body, "facebookPageUrl", form.getFacebookPageUrl());
        addIfPresent(body, "addressLine1", form.getAddressLine1());
        addIfPresent(body, "addressLine2", form.getAddressLine2());
        addIfPresent(body, "city", form.getCity());
        addIfPresent(body, "state", form.getState());
        addIfPresent(body, "postalCode", form.getPostalCode());
        addIfPresent(body, "country", form.getCountry());
        if (form.getMaxGuestCapacity() != null) {
            body.add("maxGuestCapacity", String.valueOf(form.getMaxGuestCapacity()));
        }
        if (form.getMaxCustomersPerDay() != null) {
            body.add("maxCustomersPerDay", String.valueOf(form.getMaxCustomersPerDay()));
        }
        if (form.getBasePrice() != null) {
            body.add("basePrice", form.getBasePrice().toString());
        }
        if (form.getLeadTimeDays() != null) {
            body.add("leadTimeDays", String.valueOf(form.getLeadTimeDays()));
        }
        addIfPresent(body, "storefrontOverview", form.getStorefrontOverview());
        addIfPresent(body, "paymentInstructions", form.getPaymentInstructions());
        if (form.getSearchVisible() != null) {
            body.add("searchVisible", String.valueOf(form.getSearchVisible()));
        }
        if (form.getOperatingAreas() != null) {
            form.getOperatingAreas().forEach(area -> body.add("operatingAreas", area));
        }
        if (form.getCateredEventTypes() != null) {
            form.getCateredEventTypes().forEach(type -> body.add("cateredEventTypes", type.name()));
        }
        addFileIfPresent(body, "logo", logo);
        addFileIfPresent(body, "idCard", idCard);
        addFileIfPresent(body, "selfie", selfie);
        addFileIfPresent(body, "cancellationPolicyFile", cancellationPolicyFile);
        addFileIfPresent(body, "refundTermsFile", refundTermsFile);

        return backendRestClient.put()
                .uri("/api/v1/vendors/me/settings")
                .header("Authorization", "Bearer " + jwt)
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .body(BackendVendorSettingsResponse.class);
    }

    // --- Legal documents ---

    public List<VendorLegalDocumentItem> getLegalDocuments(String jwt) {
        return get("/api/v1/vendors/me/legal-documents", jwt, new ParameterizedTypeReference<List<VendorLegalDocumentItem>>() {});
    }

    public VendorLegalDocumentItem addLegalDocument(String jwt, VendorLegalDocumentForm form, MultipartFile file) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        addIfPresent(body, "documentType", form.getDocumentType() != null ? form.getDocumentType().name() : null);
        addIfPresent(body, "label", form.getLabel());
        addFileIfPresent(body, "file", file);
        return postMultipart("/api/v1/vendors/me/legal-documents", jwt, body, VendorLegalDocumentItem.class);
    }

    public void deleteLegalDocument(String jwt, Long documentId) {
        delete("/api/v1/vendors/me/legal-documents/" + documentId, jwt);
    }

    // --- Payment methods ---

    public List<VendorPaymentMethodItem> getPaymentMethods(String jwt) {
        return get("/api/v1/vendors/me/payment-methods", jwt, new ParameterizedTypeReference<List<VendorPaymentMethodItem>>() {});
    }

    public VendorPaymentMethodItem addPaymentMethod(String jwt, VendorPaymentMethodForm form, MultipartFile qrImage) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        addIfPresent(body, "label", form.getLabel());
        addFileIfPresent(body, "qrImage", qrImage);
        return postMultipart("/api/v1/vendors/me/payment-methods", jwt, body, VendorPaymentMethodItem.class);
    }

    public void deletePaymentMethod(String jwt, Long paymentMethodId) {
        delete("/api/v1/vendors/me/payment-methods/" + paymentMethodId, jwt);
    }

    // --- Public storefront ---

    /**
     * jwt may be null - the storefront is publicly browsable (see
     * SecurityConfig's permitAll for GET /api/v1/vendors/{slug}), so an
     * anonymous visitor is a normal case, not an error. Passing a token when
     * one IS available (a logged-in planner) lets the backend record/refresh
     * a Lead for eventId, same as it always has.
     */
    /** Public (no login): the storefronts search engines may list, for sitemap.xml. */
    public java.util.List<com.web.eventsrus.model.SitemapEntry> listSitemapEntries() {
        return backendRestClient.get().uri("/api/v1/vendors/sitemap").retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .body(new ParameterizedTypeReference<java.util.List<com.web.eventsrus.model.SitemapEntry>>() {});
    }

    public VendorPublicProfile getVendorProfile(String jwt, String slug, Long eventId) {
        String uri = "/api/v1/vendors/" + slug + (eventId != null ? "?eventId=" + eventId : "");
        RestClient.RequestHeadersSpec<?> request = backendRestClient.get().uri(uri);
        if (jwt != null) {
            request = request.header("Authorization", "Bearer " + jwt);
        }
        return request.retrieve().onStatus(HttpStatusCode::isError, this::raise).body(VendorPublicProfile.class);
    }

    /**
     * Planner-initiated - requires the visiting PLANNER's own jwt, not the
     * vendor's. Multipart now (not postJson) since an optional set of
     * reference images can't ride inside a JSON body - hits
     * QuotationController#requestQuotationWithImages, the web-specific
     * sibling of the JSON endpoint eventsrus-ui (Flutter) still uses.
     */
    public VendorQuotation submitQuotationRequest(
            String jwt, Long eventId, Long vendorUserId, String plannerName, LocalDate targetDate, String message,
            List<Long> packageIds, List<MultipartFile> referenceImages) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        addIfPresent(body, "plannerName", plannerName);
        if (targetDate != null) {
            body.add("targetDate", targetDate.toString());
        }
        addIfPresent(body, "message", message);
        if (packageIds != null) {
            packageIds.forEach(id -> body.add("packageIds", id));
        }
        if (referenceImages != null) {
            referenceImages.stream()
                    .filter(file -> file != null && !file.isEmpty())
                    .forEach(file -> body.add("referenceImages", file.getResource()));
        }
        // Real endpoint is QuotationController#requestQuotationWithImages - returns a
        // QuotationResponse (VendorQuotation), NOT a conversation message.
        return postMultipart("/api/v1/events/" + eventId + "/vendors/" + vendorUserId + "/quotations", jwt, body,
                VendorQuotation.class);
    }

    /**
     * Planner-initiated - requires the visiting PLANNER's own jwt, not the
     * vendor's. Multipart now (not postJson) since an optional image
     * attachment can't ride inside a JSON body - hits
     * ConversationController#sendInquiryWithAttachment, the web-specific
     * sibling of the JSON endpoint eventsrus-ui (Flutter) still uses.
     */
    public VendorConversationMessage submitInquiry(
            String jwt, Long eventId, Long vendorUserId, String plannerName, LocalDate targetDate, String message,
            MultipartFile attachment) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        addIfPresent(body, "plannerName", plannerName);
        if (targetDate != null) {
            body.add("targetDate", targetDate.toString());
        }
        addIfPresent(body, "message", message);
        addFileIfPresent(body, "attachment", attachment);
        return postMultipart("/api/v1/events/" + eventId + "/vendors/" + vendorUserId + "/inquiries", jwt, body,
                VendorConversationMessage.class);
    }

    // --- Support tickets ---

    public List<SupportTicket> getSupportTickets(String jwt) {
        return get("/api/v1/support-tickets/me", jwt, new ParameterizedTypeReference<List<SupportTicket>>() {});
    }

    /**
     * Admin's "Vendor complaints" / "Planner complaints" split - every
     * ticket raised by a user of that role, not just the caller's own.
     * raisedByRole null means every ticket. jwt is the admin's own token
     * (see AdminSession) - the vendor-facing getSupportTicketMessages /
     * replyToSupportTicket / updateSupportTicketStatus methods below all
     * work unchanged for an admin too, since eventsrus-backend already lets
     * any admin act on any ticket, not just their own.
     */
    public List<SupportTicket> getSupportTicketsForAdmin(String jwt, String raisedByRole) {
        String uri = "/api/v1/admin/support-tickets"
                + (raisedByRole != null ? "?raisedByRole=" + raisedByRole : "");
        return get(uri, jwt, new ParameterizedTypeReference<List<SupportTicket>>() {});
    }

    public SupportTicket updateSupportTicketStatus(String jwt, Long ticketId, String status) {
        return putJson("/api/v1/support-tickets/" + ticketId + "/status", jwt, Map.of("status", status),
                SupportTicket.class);
    }

    public List<SupportTicketMessage> getSupportTicketMessages(String jwt, Long ticketId) {
        return get("/api/v1/support-tickets/" + ticketId + "/messages", jwt,
                new ParameterizedTypeReference<List<SupportTicketMessage>>() {});
    }

    public SupportTicket createSupportTicket(
            String jwt, String subject, String category, String message, Long relatedEventId, MultipartFile attachment) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        addIfPresent(body, "subject", subject);
        addIfPresent(body, "category", category);
        addIfPresent(body, "message", message);
        if (relatedEventId != null) {
            body.add("relatedEventId", relatedEventId);
        }
        addFileIfPresent(body, "attachment", attachment);
        return postMultipart("/api/v1/support-tickets", jwt, body, SupportTicket.class);
    }

    /** Returns the whole updated ticket (matches SupportTicketResponse), not just the new message. */
    public SupportTicket replyToSupportTicket(String jwt, Long ticketId, String message, MultipartFile attachment) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        addIfPresent(body, "message", message);
        addFileIfPresent(body, "attachment", attachment);
        return postMultipart("/api/v1/support-tickets/" + ticketId + "/messages", jwt, body, SupportTicket.class);
    }

    // --- Notifications (bell icon - see NotificationModelAttributes) ---

    /** Every notification for the caller, newest first - the backend doesn't paginate this yet. */
    public List<Notification> getNotifications(String jwt) {
        return get("/api/v1/notifications", jwt, new ParameterizedTypeReference<List<Notification>>() {});
    }

    public Notification markNotificationRead(String jwt, Long notificationId) {
        return backendRestClient.put()
                .uri("/api/v1/notifications/" + notificationId + "/read")
                .header("Authorization", "Bearer " + jwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .body(Notification.class);
    }

    // --- Admin (real accounts on the backend - see AdminAccountController) ---

    /**
     * Real username/password check against eventsrus-backend's admin_accounts
     * table, returning a genuine per-admin ADMIN-role JWT. Called once per
     * eventsrus-web admin login (see AdminAuthController), not per-request -
     * the caller holds onto the result for that admin's session. Returns
     * null (rather than throwing) on bad credentials or an unreachable
     * backend, so AdminAuthController can show one generic "invalid
     * username or password" message either way.
     */
    public String adminLogin(String username, String password) {
        try {
            Map<String, Object> body = backendRestClient.post()
                    .uri("/api/v1/admin/auth/login")
                    .body(Map.of("username", username, "password", password))
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {});
            return body == null ? null : (String) body.get("token");
        } catch (Exception e) {
            return null;
        }
    }

    public List<BackendAdminAccount> listAdminAccounts(String adminJwt) {
        return get("/api/v1/admin/accounts", adminJwt, new ParameterizedTypeReference<List<BackendAdminAccount>>() {});
    }

    public BackendAdminAccount createAdminAccount(String adminJwt, String username, String password) {
        return postJson("/api/v1/admin/accounts", adminJwt, Map.of("username", username, "password", password),
                BackendAdminAccount.class);
    }

    /** Self-service - the backend resolves "which admin" from the JWT itself, not a request field. */
    public void changeAdminPassword(String adminJwt, String currentPassword, String newPassword) {
        backendRestClient.put()
                .uri("/api/v1/admin/accounts/me/password")
                .header("Authorization", "Bearer " + adminJwt)
                .body(Map.of("currentPassword", currentPassword, "newPassword", newPassword))
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .toBodilessEntity();
    }

    public List<BackendAdminVendorListItem> listVendorsForAdmin(String adminJwt) {
        return get("/api/v1/admin/vendors", adminJwt, new ParameterizedTypeReference<List<BackendAdminVendorListItem>>() {});
    }

    /** Admin: email one incomplete sign-up the "finish your sign-up" reminder. */
    public BackendReminderEmailResult sendIncompleteSignupReminder(String adminJwt, Long userId) {
        return backendRestClient.post()
                .uri("/api/v1/admin/vendors/incomplete-signups/" + userId + "/reminder-email")
                .header("Authorization", "Bearer " + adminJwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .body(BackendReminderEmailResult.class);
    }

    /** Admin: email every incomplete sign-up that is allowed another reminder. */
    public List<BackendReminderEmailResult> sendAllIncompleteSignupReminders(String adminJwt) {
        return backendRestClient.post()
                .uri("/api/v1/admin/vendors/incomplete-signups/reminder-emails")
                .header("Authorization", "Bearer " + adminJwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .body(new ParameterizedTypeReference<List<BackendReminderEmailResult>>() {});
    }

    public List<BackendIncompleteVendorSignup> listIncompleteVendorSignups(String adminJwt) {
        return get("/api/v1/admin/vendors/incomplete-signups", adminJwt,
                new ParameterizedTypeReference<List<BackendIncompleteVendorSignup>>() {});
    }

    public BackendVendorVerificationDocuments getVendorVerificationDocuments(String adminJwt, Long vendorUserId) {
        return get("/api/v1/admin/vendors/" + vendorUserId + "/verification-documents", adminJwt,
                BackendVendorVerificationDocuments.class);
    }

    public List<BackendSystemSetting> listSystemSettings(String adminJwt) {
        return get("/api/v1/admin/settings", adminJwt, new ParameterizedTypeReference<List<BackendSystemSetting>>() {});
    }

    public BackendSystemSetting updateSystemSetting(String adminJwt, String key, String value) {
        return putJson("/api/v1/admin/settings/" + key, adminJwt, Map.of("value", value), BackendSystemSetting.class);
    }

    // --- Planner's own profile (any logged-in user - a vendor has one too, just reached from a different page) ---

    public PlannerProfileForm getProfile(String jwt) {
        return get("/api/v1/users/me/profile", jwt, PlannerProfileForm.class);
    }

    /**
     * Returns a fresh token, not just the saved profile - email is editable
     * here and is also the JWT subject, so a caller who changes their own
     * email needs a reissued token or their next request would fail to
     * resolve to any user (see UserController#updateProfile). The caller
     * must store this back into the session (WebSession.store) - the token
     * this method was called with becomes stale the moment this succeeds.
     */
    public BackendAuthResponse updateProfile(String jwt, PlannerProfileForm form) {
        return putJson("/api/v1/users/me/profile", jwt, form, BackendAuthResponse.class);
    }

    // --- Events Coordinator (planner-facing AI ideas/advice assistant) ---

    public CoordinatorHistory getCoordinatorHistory(String jwt, Long eventId) {
        return get("/api/v1/events/" + eventId + "/coordinator/questions", jwt, CoordinatorHistory.class);
    }

    public CoordinatorQuestion askCoordinator(String jwt, Long eventId, String question) {
        return postJson("/api/v1/events/" + eventId + "/coordinator/ask", jwt, Map.of("question", question),
                CoordinatorQuestion.class);
    }

    public BackendAdminAnalytics getAdminAnalytics(String adminJwt, int days) {
        return get("/api/v1/admin/analytics?days=" + days, adminJwt, BackendAdminAnalytics.class);
    }

    /** Invitation payments waiting for (or already given) an admin decision, as raw JSON maps. */
    public List<Map<String, Object>> listInvitationPayments(String adminJwt, String status) {
        return get("/api/v1/admin/invitations/payments?status=" + status, adminJwt,
                new ParameterizedTypeReference<List<Map<String, Object>>>() {});
    }

    public void setInvitationPaymentStatus(String adminJwt, Long id, String status) {
        backendRestClient.patch()
                .uri("/api/v1/admin/invitations/" + id + "/payment-status")
                .header("Authorization", "Bearer " + adminJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("status", status))
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .toBodilessEntity();
    }

    /** Invitation funnel report (raw JSON map: the page only displays it). */
    public Map<String, Object> getInvitationFunnel(String adminJwt, int days) {
        return get("/api/v1/admin/invitations/funnel?days=" + days, adminJwt, Map.class);
    }

    public BackendAdminDashboardStats getAdminDashboardStats(String adminJwt) {
        return get("/api/v1/admin/dashboard", adminJwt, BackendAdminDashboardStats.class);
    }

    /** AdminPlannerListItemResponse's fields match model.AdminPlannerSummary field-for-field. */
    public List<AdminPlannerSummary> listPlannersForAdmin(String adminJwt) {
        return get("/api/v1/admin/planners", adminJwt, new ParameterizedTypeReference<List<AdminPlannerSummary>>() {});
    }

    public AdminPlannerSummary getPlannerForAdmin(String adminJwt, long plannerUserId) {
        return get("/api/v1/admin/planners/" + plannerUserId, adminJwt, AdminPlannerSummary.class);
    }

    public void verifyVendor(String adminJwt, Long vendorUserId, String adminUsername) {
        String uri = "/api/v1/admin/vendors/" + vendorUserId + "/verify"
                + (adminUsername != null ? "?adminUsername=" + java.net.URLEncoder.encode(adminUsername, java.nio.charset.StandardCharsets.UTF_8) : "");
        backendRestClient.post()
                .uri(uri)
                .header("Authorization", "Bearer " + adminJwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .toBodilessEntity();
    }

    /** "View Dashboard" from admin/vendors.html - issues a real vendor-role JWT via the admin's own authority. */
    public BackendAuthResponse impersonateVendor(String adminJwt, Long vendorUserId, String adminUsername) {
        String uri = "/api/v1/admin/vendors/" + vendorUserId + "/impersonate"
                + (adminUsername != null ? "?adminUsername=" + java.net.URLEncoder.encode(adminUsername, java.nio.charset.StandardCharsets.UTF_8) : "");
        return backendRestClient.post()
                .uri(uri)
                .header("Authorization", "Bearer " + adminJwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .body(BackendAuthResponse.class);
    }

    /** "View Planner" from admin/planners.html - issues a real planner-role JWT via the admin's own authority. */
    public BackendAuthResponse impersonatePlanner(String adminJwt, Long plannerUserId, String adminUsername) {
        String uri = "/api/v1/admin/planners/" + plannerUserId + "/impersonate"
                + (adminUsername != null ? "?adminUsername=" + java.net.URLEncoder.encode(adminUsername, java.nio.charset.StandardCharsets.UTF_8) : "");
        return backendRestClient.post()
                .uri(uri)
                .header("Authorization", "Bearer " + adminJwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .body(BackendAuthResponse.class);
    }

    public void unverifyVendor(String adminJwt, Long vendorUserId) {
        backendRestClient.post()
                .uri("/api/v1/admin/vendors/" + vendorUserId + "/unverify")
                .header("Authorization", "Bearer " + adminJwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .toBodilessEntity();
    }

    /** The admin module's GCash payment-verification queue - see admin/subscription-payments.html. */
    public List<BackendSubscriptionPayment> listSubscriptionPayments(String adminJwt) {
        return get("/api/v1/admin/subscription-payments", adminJwt,
                new ParameterizedTypeReference<List<BackendSubscriptionPayment>>() {});
    }

    public void verifySubscriptionPayment(String adminJwt, Long vendorUserId) {
        backendRestClient.post()
                .uri("/api/v1/admin/subscription-payments/" + vendorUserId + "/verify")
                .header("Authorization", "Bearer " + adminJwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .toBodilessEntity();
    }

    public void rejectSubscriptionPayment(String adminJwt, Long vendorUserId, String reason) {
        backendRestClient.post()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/v1/admin/subscription-payments/" + vendorUserId + "/reject")
                        .queryParam("reason", reason)
                        .build())
                .header("Authorization", "Bearer " + adminJwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .toBodilessEntity();
    }

    /** Whichever referral (if any) this vendor was the referred party on - null if they arrived unreferred. */
    public BackendAdminReferralItem getVendorReferral(String adminJwt, Long vendorUserId) {
        return get("/api/v1/admin/vendors/" + vendorUserId + "/referral", adminJwt, BackendAdminReferralItem.class);
    }

    /** The admin module's referral oversight page - see admin/referrals.html. */
    public List<BackendAdminReferralItem> listReferralsForAdmin(String adminJwt) {
        return get("/api/v1/admin/referrals", adminJwt, new ParameterizedTypeReference<List<BackendAdminReferralItem>>() {});
    }

    public void markReferralPaid(String adminJwt, Long referralId, String remarks, MultipartFile proof) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        addIfPresent(body, "remarks", remarks);
        addFileIfPresent(body, "proof", proof);
        postMultipartBodiless("/api/v1/admin/referrals/" + referralId + "/mark-paid", adminJwt, body);
    }

    /** The admin module's ad-hoc SMS tool - see admin/sms.html. */
    public BackendSmsLogItem sendAdhocSms(String adminJwt, String number, String message) {
        return postJson("/api/v1/admin/sms/send", adminJwt, Map.of("number", number, "message", message),
                BackendSmsLogItem.class);
    }

    // ---- Moderation visibility (reports, blocks, account deletions) - read mostly, reports can be resolved.

    public List<BackendAdminReport> listAdminReports(String adminJwt) {
        return get("/api/v1/admin/reports", adminJwt, new ParameterizedTypeReference<List<BackendAdminReport>>() {});
    }

    public void resolveAdminReport(String adminJwt, Long reportId, String note) {
        postJson("/api/v1/admin/reports/" + reportId + "/resolve", adminJwt,
                java.util.Map.of("note", note == null ? "" : note), BackendAdminReport.class);
    }

    public List<BackendAdminBlock> listAdminBlocks(String adminJwt) {
        return get("/api/v1/admin/blocks", adminJwt, new ParameterizedTypeReference<List<BackendAdminBlock>>() {});
    }

    public List<BackendAdminAccountDeletion> listAdminAccountDeletions(String adminJwt) {
        return get("/api/v1/admin/account-deletions", adminJwt,
                new ParameterizedTypeReference<List<BackendAdminAccountDeletion>>() {});
    }

    public List<BackendSmsLogItem> listSmsHistory(String adminJwt) {
        return get("/api/v1/admin/sms/history", adminJwt, new ParameterizedTypeReference<List<BackendSmsLogItem>>() {});
    }

    /** Support-desk fix for a referral that was never attributed at signup - see AdminVendorController#tagReferral. */
    public void tagVendorReferral(
            String adminJwt, Long vendorUserId, String referrerCode, String status, java.math.BigDecimal commissionAmount) {
        StringBuilder uri = new StringBuilder("/api/v1/admin/vendors/" + vendorUserId + "/referral")
                .append("?referrerCode=").append(java.net.URLEncoder.encode(referrerCode, java.nio.charset.StandardCharsets.UTF_8))
                .append("&status=").append(status);
        if (commissionAmount != null) {
            uri.append("&commissionAmount=").append(commissionAmount);
        }
        backendRestClient.post()
                .uri(uri.toString())
                .header("Authorization", "Bearer " + adminJwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .toBodilessEntity();
    }

    /** Support tool: give one supplier more access time - see AdminVendorController#extendSubscription on the backend. */
    public BackendExtendAccessResult extendVendorAccess(
            String adminJwt, Long vendorUserId, int days, String reason, String adminUsername) {
        StringBuilder uri = new StringBuilder("/api/v1/admin/vendors/" + vendorUserId + "/extend-subscription")
                .append("?days=").append(days)
                .append("&reason=").append(java.net.URLEncoder.encode(reason, java.nio.charset.StandardCharsets.UTF_8));
        if (adminUsername != null && !adminUsername.isBlank()) {
            uri.append("&adminUsername=").append(java.net.URLEncoder.encode(adminUsername, java.nio.charset.StandardCharsets.UTF_8));
        }
        return backendRestClient.post()
                .uri(uri.toString())
                .header("Authorization", "Bearer " + adminJwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .body(BackendExtendAccessResult.class);
    }

    public void setTopVendor(String adminJwt, Long vendorUserId, boolean topVendor) {
        backendRestClient.post()
                .uri("/api/v1/admin/vendors/" + vendorUserId + (topVendor ? "/mark-top" : "/unmark-top"))
                .header("Authorization", "Bearer " + adminJwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .toBodilessEntity();
    }

    // --- Reviews ---

    public VendorReview submitReview(String jwt, Long bookingId, int rating, String comment) {
        return postJson("/api/v1/bookings/" + bookingId + "/review", jwt,
                Map.of("rating", rating, "comment", comment), VendorReview.class);
    }

    public VendorReview updateReview(String jwt, Long reviewId, int rating, String comment) {
        return putJson("/api/v1/reviews/" + reviewId, jwt,
                Map.of("rating", rating, "comment", comment), VendorReview.class);
    }

    public void setReviewHidden(String adminJwt, Long reviewId, boolean hidden) {
        backendRestClient.post()
                .uri("/api/v1/admin/reviews/" + reviewId + (hidden ? "/hide" : "/unhide"))
                .header("Authorization", "Bearer " + adminJwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .toBodilessEntity();
    }

    // --- Invitation drafts ("My invitations" dashboard) ---

    public List<Map<String, Object>> listInvitationDrafts(String jwt) {
        return get("/api/v1/invitation-drafts", jwt, new ParameterizedTypeReference<List<Map<String, Object>>>() {});
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getInvitationDraft(String jwt, Long id) {
        return get("/api/v1/invitation-drafts/" + id, jwt, Map.class);
    }

    /** id null creates a new draft, otherwise updates that one. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> saveInvitationDraft(String jwt, Long id, Map<String, Object> body) {
        return id == null
                ? postJson("/api/v1/invitation-drafts", jwt, body, Map.class)
                : putJson("/api/v1/invitation-drafts/" + id, jwt, body, Map.class);
    }

    public void deleteInvitationDraft(String jwt, Long id) {
        delete("/api/v1/invitation-drafts/" + id, jwt);
    }

    // --- Shared request helpers ---

    private <T> T get(String uri, String jwt, Class<T> type) {
        return backendRestClient.get()
                .uri(uri)
                .header("Authorization", "Bearer " + jwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .body(type);
    }

    private <T> T get(String uri, String jwt, ParameterizedTypeReference<T> type) {
        return backendRestClient.get()
                .uri(uri)
                .header("Authorization", "Bearer " + jwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .body(type);
    }

    private <T> T postJson(String uri, String jwt, Object body, Class<T> type) {
        return backendRestClient.post()
                .uri(uri)
                .header("Authorization", "Bearer " + jwt)
                .body(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .body(type);
    }

    private <T> T putJson(String uri, String jwt, Object body, Class<T> type) {
        return backendRestClient.put()
                .uri(uri)
                .header("Authorization", "Bearer " + jwt)
                .body(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .body(type);
    }

    private void putJsonBodiless(String uri, String jwt, Object body) {
        backendRestClient.put()
                .uri(uri)
                .header("Authorization", "Bearer " + jwt)
                .body(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .toBodilessEntity();
    }

    private <T> T postMultipart(String uri, String jwt, MultiValueMap<String, Object> body, Class<T> type) {
        return backendRestClient.post()
                .uri(uri)
                .header("Authorization", "Bearer " + jwt)
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .body(type);
    }

    private void postMultipartBodiless(String uri, String jwt, MultiValueMap<String, Object> body) {
        backendRestClient.post()
                .uri(uri)
                .header("Authorization", "Bearer " + jwt)
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .toBodilessEntity();
    }

    private void delete(String uri, String jwt) {
        backendRestClient.delete()
                .uri(uri)
                .header("Authorization", "Bearer " + jwt)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .toBodilessEntity();
    }

    private void addIfPresent(MultiValueMap<String, Object> body, String key, String value) {
        if (value != null && !value.isBlank()) {
            body.add(key, value);
        }
    }

    private void addFileIfPresent(MultiValueMap<String, Object> body, String key, MultipartFile file) {
        if (file != null && !file.isEmpty()) {
            body.add(key, file.getResource());
        }
    }

    @SuppressWarnings("unchecked")
    private void raise(org.springframework.http.HttpRequest request,
            org.springframework.http.client.ClientHttpResponse response) throws java.io.IOException {
        // Read the raw body once (before any parsing attempt) so a failure to
        // reach eventsrus-backend - private networking hiccup, an unexpected
        // proxy in front of it, anything that isn't the app's own JSON error
        // shape - is still fully visible in this service's own logs instead
        // of silently collapsing into the generic fallback message below.
        String rawBody = new String(response.getBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        log.error("Backend call failed: {} {} -> {} body={}",
                request.getMethod(), request.getURI(), response.getStatusCode(), rawBody);
        String message;
        try {
            Map<String, Object> body = (Map<String, Object>) objectMapper.readValue(rawBody, Map.class);
            message = messageFrom(body);
        } catch (Exception e) {
            message = "Request to eventsrus-backend failed (" + response.getStatusCode() + ")";
        }
        throw new BackendApiException(message, response.getStatusCode().value());
    }

    /**
     * The text shown to the user for a backend error. A validation error from the backend is
     * {"message":"Validation failed","fieldErrors":{"businessTypes":"Select at least one business type"}} -
     * on its own "Validation failed" tells the person nothing, so the field messages are appended:
     * "Validation failed: Select at least one business type". A default Jakarta message such as
     * "must not be blank" has no subject, so the humanised field name goes in front of it
     * ("Business name must not be blank").
     */
    @SuppressWarnings("unchecked")
    static String messageFrom(Map<String, Object> body) {
        String message = String.valueOf(body.getOrDefault("message", "Request to eventsrus-backend failed"));
        Object fieldErrors = body.get("fieldErrors");
        if (fieldErrors instanceof Map<?, ?> map && !map.isEmpty()) {
            java.util.List<String> parts = new java.util.ArrayList<>();
            for (Map.Entry<String, Object> entry : new java.util.TreeMap<>((Map<String, Object>) map).entrySet()) {
                String detail = String.valueOf(entry.getValue());
                boolean customSentence = !detail.isEmpty() && Character.isUpperCase(detail.charAt(0));
                parts.add(customSentence ? detail : humanize(entry.getKey()) + " " + detail);
            }
            return message + ": " + String.join("; ", parts);
        }
        return message;
    }

    /** "businessName" becomes "Business name". */
    private static String humanize(String fieldName) {
        String spaced = fieldName.replaceAll("([a-z0-9])([A-Z])", "$1 $2").toLowerCase();
        return spaced.isEmpty() ? spaced : Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }
}
