package uz.mylive.planner.billing.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.mylive.planner.billing.api.BillingApi;
import uz.mylive.planner.billing.domain.Plan;
import uz.mylive.planner.billing.domain.Subscription;
import uz.mylive.planner.billing.infrastructure.PlanRepository;
import uz.mylive.planner.billing.infrastructure.SubscriptionRepository;
import uz.mylive.planner.identity.api.IdentityApi;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
public class BillingService implements BillingApi {

    private final PlanRepository planRepo;
    private final SubscriptionRepository subRepo;
    private final IdentityApi identityApi;

    public BillingService(PlanRepository planRepo, SubscriptionRepository subRepo, IdentityApi identityApi) {
        this.planRepo = planRepo;
        this.subRepo = subRepo;
        this.identityApi = identityApi;
    }

    public List<Plan> listPlans() {
        return planRepo.findAllByActiveTrueOrderByPriceAsc();
    }

    @Transactional
    public Subscription activateSubscription(UUID userId, String planCode, String provider, String externalId, int days) {
        Plan plan = planRepo.findByCode(planCode)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Tarif topilmadi: " + planCode));
        Subscription sub = new Subscription();
        sub.setUserId(userId);
        sub.setPlanId(plan.getId());
        sub.setProvider(provider);
        sub.setExternalSubId(externalId);
        sub.setStatus("ACTIVE");
        sub.setCurrentPeriodEnd(Instant.now().plus(days, ChronoUnit.DAYS));
        Subscription saved = subRepo.save(sub);

        identityApi.updatePlan(userId, "FREE".equalsIgnoreCase(plan.getCode()) ? "FREE" : "PREMIUM");
        return saved;
    }

    @Override
    public long countActiveSubscriptions() {
        return subRepo.countByStatus("ACTIVE");
    }

    @Override
    public BigDecimal calculateMrrUzs() {
        return BigDecimal.valueOf(countActiveSubscriptions()).multiply(new BigDecimal("29000"));
    }

    @Override
    @Transactional
    public void grantPromoPremium(UUID userId, int days) {
        Plan plan = planRepo.findByCode("PREMIUM_MONTHLY")
                .orElseGet(() -> {
                    Plan p = new Plan();
                    p.setCode("PREMIUM_MONTHLY");
                    p.setName("Premium Oylik");
                    p.setPeriod("MONTHLY");
                    p.setPrice(new BigDecimal("29000"));
                    return planRepo.save(p);
                });
        Subscription sub = new Subscription();
        sub.setUserId(userId);
        sub.setPlanId(plan.getId());
        sub.setProvider("PROMO");
        sub.setStatus("ACTIVE");
        sub.setAutoRenew(false);
        sub.setCurrentPeriodEnd(Instant.now().plus(days, ChronoUnit.DAYS));
        subRepo.save(sub);
        identityApi.updatePlan(userId, "PREMIUM");
    }

    @Override
    public List<SubscriptionSummary> listRecentSubscriptions() {
        return subRepo.findAll().stream()
                .map(s -> new SubscriptionSummary(s.getId(), s.getUserId(), s.getProvider(), s.getStatus(), s.getCurrentPeriodEnd()))
                .toList();
    }
}
