package uz.mylive.planner.billing.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import uz.mylive.planner.billing.api.EntitlementApi;
import uz.mylive.planner.billing.application.BillingService;
import uz.mylive.planner.billing.domain.Plan;
import uz.mylive.planner.billing.domain.Subscription;
import uz.mylive.planner.shared.security.CurrentUser;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/billing")
public class BillingController {

    private final BillingService billingService;
    private final EntitlementApi entitlements;

    public BillingController(BillingService billingService, EntitlementApi entitlements) {
        this.billingService = billingService;
        this.entitlements = entitlements;
    }

    /** What the caller's plan allows. The app shows these numbers and never hardcodes its own. */
    @GetMapping("/entitlements")
    public EntitlementApi.Entitlements entitlements(@AuthenticationPrincipal Jwt jwt) {
        return entitlements.forPlan(CurrentUser.isPremium(jwt));
    }

    @GetMapping("/plans")
    public List<Plan> getPlans() {
        return billingService.listPlans();
    }

    /** planCode is accepted for older clients but ignored: the plan comes from the verified purchase. */
    public record GoogleVerifyRequest(String planCode, @NotBlank String purchaseToken) {}

    @PostMapping("/google/verify")
    public Subscription verifyGooglePlay(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody GoogleVerifyRequest req) {
        return billingService.verifyGooglePlayPurchase(CurrentUser.id(jwt), req.purchaseToken());
    }

    /** Google Play real-time developer notifications (Pub/Sub push). Other providers are not supported yet. */
    @PostMapping("/webhooks/google-play")
    public Map<String, Object> googlePlayNotification(@RequestParam(required = false) String token,
                                                      @RequestBody(required = false) Map<String, Object> payload) {
        billingService.handleGooglePlayNotification(token, payload);
        return Map.of("received", true);
    }
}
