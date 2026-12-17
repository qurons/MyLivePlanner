package uz.mylive.planner.notification.application;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.mylive.planner.finance.api.BudgetThresholdReachedEvent;
import uz.mylive.planner.notification.domain.NotificationJob;
import uz.mylive.planner.notification.infrastructure.NotificationJobRepository;

import java.time.Instant;
import java.util.Map;

@Service
public class NotificationService {

    private final NotificationJobRepository jobRepo;

    public NotificationService(NotificationJobRepository jobRepo) {
        this.jobRepo = jobRepo;
    }

    @EventListener
    @Transactional
    public void onBudgetThreshold(BudgetThresholdReachedEvent event) {
        NotificationJob job = new NotificationJob();
        job.setUserId(event.userId());
        job.setType("BUDGET_THRESHOLD_" + event.thresholdPercent());
        job.setPayload(Map.of(
                "categoryId", event.categoryId().toString(),
                "periodMonth", event.periodMonth(),
                "thresholdPercent", event.thresholdPercent(),
                "spent", event.spent().toPlainString(),
                "limitAmount", event.limitAmount().toPlainString()
        ));
        job.setSendAt(Instant.now());
        jobRepo.save(job);
    }
}
