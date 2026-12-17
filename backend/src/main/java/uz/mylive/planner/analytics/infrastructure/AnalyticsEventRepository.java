package uz.mylive.planner.analytics.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.analytics.domain.AnalyticsEvent;

import java.util.UUID;

public interface AnalyticsEventRepository extends JpaRepository<AnalyticsEvent, UUID> {
    long countByName(String name);
}
