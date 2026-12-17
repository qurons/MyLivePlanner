package uz.mylive.planner.billing.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.billing.domain.Subscription;

import java.util.List;
import java.util.UUID;

public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {
    List<Subscription> findAllByUserIdOrderByCreatedAtDesc(UUID userId);
    long countByStatus(String status);
}
