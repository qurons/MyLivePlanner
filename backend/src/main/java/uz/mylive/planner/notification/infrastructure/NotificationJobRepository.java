package uz.mylive.planner.notification.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.notification.domain.NotificationJob;

import java.util.List;
import java.util.UUID;

public interface NotificationJobRepository extends JpaRepository<NotificationJob, UUID> {
    List<NotificationJob> findAllByUserIdOrderBySendAtDesc(UUID userId);
}
