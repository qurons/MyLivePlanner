package uz.mylive.planner.analytics.application;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.mylive.planner.analytics.domain.AnalyticsEvent;
import uz.mylive.planner.analytics.infrastructure.AnalyticsEventRepository;
import uz.mylive.planner.finance.api.TransactionCreatedEvent;
import uz.mylive.planner.identity.api.UserCreatedEvent;
import uz.mylive.planner.planning.api.TaskCompletedEvent;

import java.util.Map;

@Service
public class AnalyticsService {

    private final AnalyticsEventRepository repo;

    public AnalyticsService(AnalyticsEventRepository repo) {
        this.repo = repo;
    }

    @EventListener
    @Transactional
    public void onUserCreated(UserCreatedEvent event) {
        record(event.userId(), "USER_REGISTERED", Map.of("locale", event.locale()));
    }

    @EventListener
    @Transactional
    public void onTaskCompleted(TaskCompletedEvent event) {
        record(event.userId(), "TASK_COMPLETED", Map.of("taskId", event.taskId().toString()));
    }

    @EventListener
    @Transactional
    public void onTransactionCreated(TransactionCreatedEvent event) {
        record(event.userId(), "TRANSACTION_CREATED", Map.of("type", event.type()));
    }

    private void record(java.util.UUID userId, String name, Map<String, Object> props) {
        AnalyticsEvent ev = new AnalyticsEvent();
        ev.setUserId(userId);
        ev.setName(name);
        ev.setProps(props);
        repo.save(ev);
    }
}
