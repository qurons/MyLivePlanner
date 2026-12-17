package uz.mylive.planner.billing.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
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

    public BillingController(BillingService billingService) {
        this.billingService = billingService;
    }

    @GetMapping("/plans")
    public List<Plan> getPlans() {
        return billingService.listPlans();
    }

    public record GoogleVerifyRequest(@NotBlank String planCode, @NotBlank String purchaseToken) {}

    @PostMapping("/google/verify")
    public Subscription verifyGooglePlay(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody GoogleVerifyRequest req) {
        int days = req.planCode().contains("YEAR") ? 365 : 30;
        return billingService.activateSubscription(CurrentUser.id(jwt), req.planCode(), "GOOGLE_PLAY", req.purchaseToken(), days);
    }

    @PostMapping("/webhooks/{provider}")
    public Map<String, Object> paymentWebhook(@PathVariable String provider, @RequestBody Map<String, Object> payload) {
        // Production: verify provider HMAC / basic auth signature & IP allowlist (TZ 14.1)
        return Map.of("received", true, "provider", provider.toUpperCase());
    }
}
