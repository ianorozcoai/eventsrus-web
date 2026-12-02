package com.web.eventsrus.controller;

import com.web.eventsrus.admin.AdminSession;
import com.web.eventsrus.backend.BackendAdminVendorListItem;
import com.web.eventsrus.backend.BackendApiException;
import com.web.eventsrus.backend.BackendAuthResponse;
import com.web.eventsrus.backend.BackendClient;
import com.web.eventsrus.backend.BackendSubscriptionPayment;
import com.web.eventsrus.backend.WebSession;
import com.web.eventsrus.model.BusinessType;
import com.web.eventsrus.model.PhilippineProvinces;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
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
 * The admin module - dashboard totals, a read-only Planner directory and
 * Vendor directory, and admin-account management. Real eventsrus-backend
 * data now, same pattern as AdminVerificationController/AdminSupportTicketController
 * (an admin session's real ADMIN-role JWT, issued at login time - see
 * AdminSession/AdminAuthController) - falls back to a friendly "backend
 * unavailable" notice rather than a stack trace if that token is missing.
 */
@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final BackendClient backendClient;

    @GetMapping("/dashboard")
    public String dashboard(HttpSession session, Model model) {
        model.addAttribute("activePage", "dashboard");
        String jwt = AdminSession.token(session);
        if (jwt == null) {
            model.addAttribute("backendUnavailable", true);
            return "admin/dashboard";
        }
        try {
            var stats = backendClient.getAdminDashboardStats(jwt);
            model.addAttribute("backendUnavailable", false);
            model.addAttribute("plannerCount", stats.plannerCount());
            model.addAttribute("vendorCount", stats.vendorCount());
            model.addAttribute("vendorTicketCount", stats.vendorTicketCount());
            model.addAttribute("newVendorTicketCount", stats.newVendorTicketCount());
            model.addAttribute("newPlannerTicketCount", stats.newPlannerTicketCount());
            model.addAttribute("incompleteVendorSignupCount", stats.incompleteVendorSignupCount());
            model.addAttribute("supplierCountsByBusinessType", stats.supplierCountsByBusinessType());
        } catch (BackendApiException e) {
            model.addAttribute("backendUnavailable", true);
        }
        return "admin/dashboard";
    }

    @GetMapping("/planners")
    public String planners(HttpSession session, Model model) {
        model.addAttribute("activePage", "planners");
        String jwt = AdminSession.token(session);
        if (jwt == null) {
            model.addAttribute("backendUnavailable", true);
            model.addAttribute("planners", List.of());
            return "admin/planners";
        }
        try {
            model.addAttribute("backendUnavailable", false);
            model.addAttribute("planners", backendClient.listPlannersForAdmin(jwt));
        } catch (BackendApiException e) {
            model.addAttribute("backendUnavailable", true);
            model.addAttribute("planners", List.of());
        }
        return "admin/planners";
    }

    /** "View Planner" - opens this planner's real account for the admin; the admin's own session is untouched. */
    @PostMapping("/planners/{userId}/view-account")
    public String viewPlannerAccount(@PathVariable Long userId, HttpSession session, RedirectAttributes redirectAttributes) {
        String jwt = AdminSession.token(session);
        if (jwt == null) {
            redirectAttributes.addFlashAttribute("plannersError", "Not connected to eventsrus-backend right now - log out and back in to retry.");
            return "redirect:/admin/planners";
        }
        try {
            BackendAuthResponse auth = backendClient.impersonatePlanner(jwt, userId, AdminSession.username(session));
            WebSession.store(session, auth);
            WebSession.markImpersonating(session);
        } catch (BackendApiException e) {
            redirectAttributes.addFlashAttribute("plannersError", e.getMessage());
            return "redirect:/admin/planners";
        }
        return "redirect:/planner/dashboard";
    }

    @PostMapping("/planners/exit-impersonation")
    public String exitPlannerImpersonation(HttpSession session) {
        WebSession.clear(session);
        return "redirect:/admin/planners";
    }

    @GetMapping("/planners/{id}")
    public String plannerProfile(@PathVariable long id, HttpSession session, Model model) {
        model.addAttribute("activePage", "planners");
        String jwt = AdminSession.token(session);
        if (jwt == null) {
            return "redirect:/admin/planners";
        }
        try {
            model.addAttribute("planner", backendClient.getPlannerForAdmin(jwt, id));
        } catch (BackendApiException e) {
            return "redirect:/admin/planners";
        }
        return "admin/planner-profile";
    }

    @GetMapping("/vendors")
    public String vendors(HttpSession session, Model model) {
        model.addAttribute("activePage", "vendors");
        // Static reference data for the client-side business-type/operating-
        // area filters below the Vendors table - not a backend call, so
        // these populate even if the backend itself is unreachable.
        model.addAttribute("businessTypes", BusinessType.displayOrder());
        model.addAttribute("operatingAreaOptions", PhilippineProvinces.OPERATING_AREA_OPTIONS);
        String jwt = AdminSession.token(session);
        if (jwt == null) {
            model.addAttribute("backendUnavailable", true);
            model.addAttribute("vendors", List.of());
            model.addAttribute("testVendors", List.of());
            model.addAttribute("incompleteSignups", List.of());
            model.addAttribute("paymentOverdueVendors", List.of());
            model.addAttribute("neverSubscribedVendors", List.of());
            return "admin/vendors";
        }
        try {
            model.addAttribute("backendUnavailable", false);
            // Test/fake accounts (see User.fakeAccount, AdminVendorImpersonation
            // work) get their own tab rather than mixing into the real Vendors
            // list - admins reviewing real vendors shouldn't have to mentally
            // filter out seeded test data.
            Map<Boolean, List<BackendAdminVendorListItem>> partitioned = backendClient.listVendorsForAdmin(jwt).stream()
                    .collect(Collectors.partitioningBy(BackendAdminVendorListItem::fakeAccount));
            model.addAttribute("vendors", partitioned.get(false));
            model.addAttribute("testVendors", partitioned.get(true));
            model.addAttribute("incompleteSignups", backendClient.listIncompleteVendorSignups(jwt));
            // A real (PAYPAL/GCASH) subscription that's lapsed or in its
            // grace period - see BackendAdminVendorListItem#isPaymentOverdue,
            // which mirrors VendorPlanService's grace-period logic rather
            // than trusting a possibly-stale stored status column. Drawn
            // from the real vendors list only, not the test-account tab.
            model.addAttribute("paymentOverdueVendors", partitioned.get(false).stream()
                    .filter(BackendAdminVendorListItem::isPaymentOverdue)
                    .toList());
            // Never had any subscription row at all - still seeing the
            // mandatory paywall since their very first dashboard visit,
            // with zero payment action taken (no GCash submission, no
            // PayPal attempt). Distinct from Payment Overdue above, which
            // requires having HAD a real subscription that later lapsed.
            model.addAttribute("neverSubscribedVendors", partitioned.get(false).stream()
                    .filter(v -> v.billingSource() == null)
                    .toList());
        } catch (BackendApiException e) {
            model.addAttribute("backendUnavailable", true);
            model.addAttribute("vendors", List.of());
            model.addAttribute("testVendors", List.of());
            model.addAttribute("incompleteSignups", List.of());
            model.addAttribute("paymentOverdueVendors", List.of());
            model.addAttribute("neverSubscribedVendors", List.of());
        }
        return "admin/vendors";
    }

    /**
     * "View Dashboard" - opens this vendor's real dashboard for the admin,
     * without that vendor's own Google login (see AdminVendorController
     * #impersonate on the backend). Stores a completely normal vendor
     * WebSession, plus one extra marker so the vendor-shell can show a
     * "Viewing as ... - Exit" banner (see fragments/common.html) - the admin's
     * own AdminSession is untouched throughout, so exiting is a plain
     * WebSession clear, not a re-login.
     */
    @PostMapping("/vendors/{userId}/view-dashboard")
    public String viewVendorDashboard(@PathVariable Long userId, HttpSession session, RedirectAttributes redirectAttributes) {
        String jwt = AdminSession.token(session);
        if (jwt == null) {
            redirectAttributes.addFlashAttribute("vendorsError", "Not connected to eventsrus-backend right now - log out and back in to retry.");
            return "redirect:/admin/vendors";
        }
        try {
            BackendAuthResponse auth = backendClient.impersonateVendor(jwt, userId, AdminSession.username(session));
            WebSession.store(session, auth);
            WebSession.markImpersonating(session);
        } catch (BackendApiException e) {
            redirectAttributes.addFlashAttribute("vendorsError", e.getMessage());
            return "redirect:/admin/vendors";
        }
        return "redirect:/vendor/dashboard";
    }

    /**
     * "Extend access" from the Vendors tables: gives one supplier more access time (the days are added on top of
     * where their access ends now). The reason is required and is kept in the supplier's history.
     */
    @PostMapping("/vendors/{userId}/extend-access")
    public String extendVendorAccess(
            @PathVariable Long userId, @RequestParam int days, @RequestParam String reason,
            HttpSession session, RedirectAttributes redirectAttributes) {
        String jwt = AdminSession.token(session);
        if (jwt == null) {
            redirectAttributes.addFlashAttribute("vendorsError", "Not connected to eventsrus-backend right now - log out and back in to retry.");
            return "redirect:/admin/vendors";
        }
        try {
            var result = backendClient.extendVendorAccess(jwt, userId, days, reason, AdminSession.username(session));
            String until = result.accessEndsAt() == null ? "" : " Access now runs until "
                    + java.time.format.DateTimeFormatter.ofPattern("MMMM d, yyyy", java.util.Locale.ENGLISH)
                            .withZone(java.time.ZoneId.of("Asia/Manila")).format(result.accessEndsAt()) + ".";
            redirectAttributes.addFlashAttribute("vendorsSuccess", "Added " + result.daysAdded() + " days." + until);
        } catch (BackendApiException e) {
            redirectAttributes.addFlashAttribute("vendorsError", e.getMessage());
        }
        return "redirect:/admin/vendors";
    }

    /** The "Email reminder" button on the Incomplete Sign-ups tab. */
    @PostMapping("/vendors/incomplete-signups/{userId}/reminder-email")
    public String emailIncompleteSignup(@PathVariable Long userId, HttpSession session, RedirectAttributes redirectAttributes) {
        String jwt = AdminSession.token(session);
        if (jwt == null) {
            redirectAttributes.addFlashAttribute("vendorsError", "Not connected to eventsrus-backend right now - log out and back in to retry.");
            return "redirect:/admin/vendors";
        }
        try {
            addReminderFlash(redirectAttributes, List.of(backendClient.sendIncompleteSignupReminder(jwt, userId)));
        } catch (BackendApiException e) {
            redirectAttributes.addFlashAttribute("vendorsError", e.getMessage());
        }
        return "redirect:/admin/vendors";
    }

    /** The "Email everyone" button on the Incomplete Sign-ups tab. */
    @PostMapping("/vendors/incomplete-signups/reminder-emails")
    public String emailAllIncompleteSignups(HttpSession session, RedirectAttributes redirectAttributes) {
        String jwt = AdminSession.token(session);
        if (jwt == null) {
            redirectAttributes.addFlashAttribute("vendorsError", "Not connected to eventsrus-backend right now - log out and back in to retry.");
            return "redirect:/admin/vendors";
        }
        try {
            addReminderFlash(redirectAttributes, backendClient.sendAllIncompleteSignupReminders(jwt));
        } catch (BackendApiException e) {
            redirectAttributes.addFlashAttribute("vendorsError", e.getMessage());
        }
        return "redirect:/admin/vendors";
    }

    /** Plain-language summary of what the backend did: how many were emailed and why anyone was skipped. */
    static String reminderSummary(List<com.web.eventsrus.backend.BackendReminderEmailResult> results) {
        if (results.isEmpty()) {
            return "There is nobody to email.";
        }
        long sent = results.stream().filter(r -> "SENT".equals(r.outcome())).count();
        long tooSoon = results.stream().filter(r -> "TOO_SOON".equals(r.outcome())).count();
        long limit = results.stream().filter(r -> "LIMIT_REACHED".equals(r.outcome())).count();
        long off = results.stream().filter(r -> "EMAIL_OFF".equals(r.outcome())).count();
        long failed = results.stream().filter(r -> "FAILED".equals(r.outcome())).count();
        long other = results.size() - sent - tooSoon - limit - off - failed;
        if (off > 0) {
            return "Email is switched off on this server, so nothing was sent.";
        }
        StringBuilder text = new StringBuilder(sent == 1 ? "1 reminder email sent." : sent + " reminder emails sent.");
        if (tooSoon > 0) {
            text.append(" ").append(tooSoon).append(" skipped: emailed less than 7 days ago.");
        }
        if (limit > 0) {
            text.append(" ").append(limit).append(" skipped: already got 3 reminders.");
        }
        if (other > 0) {
            text.append(" ").append(other).append(" skipped: no longer an incomplete sign-up.");
        }
        if (failed > 0) {
            text.append(" ").append(failed).append(" could not be sent - try again in a minute.");
        }
        return text.toString();
    }

    private void addReminderFlash(RedirectAttributes redirectAttributes, List<com.web.eventsrus.backend.BackendReminderEmailResult> results) {
        boolean problem = results.stream().anyMatch(r -> "FAILED".equals(r.outcome()) || "EMAIL_OFF".equals(r.outcome()));
        redirectAttributes.addFlashAttribute(problem ? "vendorsError" : "vendorsSuccess", reminderSummary(results));
    }

    @PostMapping("/vendors/exit-impersonation")
    public String exitImpersonation(HttpSession session) {
        WebSession.clear(session);
        return "redirect:/admin/vendors";
    }

    @GetMapping("/admins")
    public String admins(HttpSession session, Model model) {
        model.addAttribute("activePage", "admins");
        String jwt = AdminSession.token(session);
        if (jwt == null) {
            model.addAttribute("backendUnavailable", true);
            model.addAttribute("admins", List.of());
            return "admin/admins";
        }
        try {
            model.addAttribute("backendUnavailable", false);
            model.addAttribute("admins", backendClient.listAdminAccounts(jwt));
        } catch (BackendApiException e) {
            model.addAttribute("backendUnavailable", true);
            model.addAttribute("admins", List.of());
        }
        return "admin/admins";
    }

    @PostMapping("/admins")
    public String createAdmin(
            @RequestParam String username, @RequestParam String password,
            HttpSession session, RedirectAttributes redirectAttributes) {
        String jwt = AdminSession.token(session);
        if (jwt == null) {
            redirectAttributes.addFlashAttribute("adminsError", "Not connected to eventsrus-backend right now.");
            return "redirect:/admin/admins";
        }
        String trimmedUsername = username == null ? "" : username.trim();
        if (trimmedUsername.isBlank() || password == null || password.length() < 8) {
            redirectAttributes.addFlashAttribute(
                    "adminsError", "Username is required and password must be at least 8 characters.");
            return "redirect:/admin/admins";
        }
        try {
            backendClient.createAdminAccount(jwt, trimmedUsername, password);
            redirectAttributes.addFlashAttribute("adminCreated", true);
        } catch (BackendApiException e) {
            redirectAttributes.addFlashAttribute("adminsError", e.getMessage());
        }
        return "redirect:/admin/admins";
    }

    @PostMapping("/admins/password")
    public String changePassword(
            @RequestParam String currentPassword, @RequestParam String newPassword,
            HttpSession session, RedirectAttributes redirectAttributes) {
        String jwt = AdminSession.token(session);
        if (jwt == null) {
            redirectAttributes.addFlashAttribute("passwordError", "Not connected to eventsrus-backend right now.");
            return "redirect:/admin/admins";
        }
        if (newPassword == null || newPassword.length() < 8) {
            redirectAttributes.addFlashAttribute("passwordError", "New password must be at least 8 characters.");
            return "redirect:/admin/admins";
        }
        try {
            backendClient.changeAdminPassword(jwt, currentPassword, newPassword);
            redirectAttributes.addFlashAttribute("passwordChanged", true);
        } catch (BackendApiException e) {
            redirectAttributes.addFlashAttribute("passwordError", e.getMessage());
        }
        return "redirect:/admin/admins";
    }

    @GetMapping("/settings")
    public String settings(HttpSession session, Model model) {
        model.addAttribute("activePage", "settings");
        String jwt = AdminSession.token(session);
        if (jwt == null) {
            model.addAttribute("backendUnavailable", true);
            model.addAttribute("settings", List.of());
            return "admin/settings";
        }
        try {
            model.addAttribute("backendUnavailable", false);
            model.addAttribute("settings", backendClient.listSystemSettings(jwt));
        } catch (BackendApiException e) {
            model.addAttribute("backendUnavailable", true);
            model.addAttribute("settings", List.of());
        }
        return "admin/settings";
    }

    @PostMapping("/settings/{key}")
    public String updateSetting(
            @PathVariable String key, @RequestParam String value,
            HttpSession session, RedirectAttributes redirectAttributes) {
        String jwt = AdminSession.token(session);
        if (jwt == null) {
            redirectAttributes.addFlashAttribute("settingsError", "Not connected to eventsrus-backend right now.");
            return "redirect:/admin/settings";
        }
        try {
            backendClient.updateSystemSetting(jwt, key, value);
            redirectAttributes.addFlashAttribute("settingUpdated", true);
        } catch (BackendApiException e) {
            redirectAttributes.addFlashAttribute("settingsError", e.getMessage());
        }
        return "redirect:/admin/settings";
    }
}
