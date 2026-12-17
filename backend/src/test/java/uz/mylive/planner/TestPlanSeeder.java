package uz.mylive.planner;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import uz.mylive.planner.billing.domain.Plan;
import uz.mylive.planner.billing.infrastructure.PlanRepository;

import java.math.BigDecimal;

/** Tests run on H2 without Flyway, so the plans that V5 seeds in real databases are added here. */
@Component
@Profile("test")
class TestPlanSeeder {

    private final PlanRepository planRepo;

    TestPlanSeeder(PlanRepository planRepo) {
        this.planRepo = planRepo;
    }

    @EventListener(ApplicationReadyEvent.class)
    void seed() {
        seed("FREE", "FREE", "0");
        seed("PREMIUM_MONTHLY", "MONTHLY", "29000");
        seed("PREMIUM_YEARLY", "YEARLY", "249000");
    }

    private void seed(String code, String period, String price) {
        if (planRepo.findByCode(code).isPresent()) {
            return;
        }
        Plan p = new Plan();
        p.setCode(code);
        p.setName(code);
        p.setPeriod(period);
        p.setPrice(new BigDecimal(price));
        planRepo.save(p);
    }
}
