package uz.mylive.planner.billing.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.billing.domain.Subscription;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {
    List<Subscription> findAllByUserIdOrderByCreatedAtDesc(UUID userId);
    long countByStatus(String status);

    Optional<Subscription> findByProviderAndExternalSubId(String provider, String externalSubId);

    List<Subscription> findAllByStatusInAndCurrentPeriodEndBefore(Collection<String> statuses, Instant before);

    boolean existsByUserIdAndStatusInAndCurrentPeriodEndAfter(UUID userId, Collection<String> statuses, Instant after);
}
