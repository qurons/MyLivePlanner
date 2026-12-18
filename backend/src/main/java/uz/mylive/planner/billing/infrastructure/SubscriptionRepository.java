package uz.mylive.planner.billing.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import uz.mylive.planner.billing.domain.Subscription;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {
    List<Subscription> findAllByUserIdOrderByCreatedAtDesc(UUID userId);
    List<Subscription> findTop200ByOrderByCreatedAtDesc();
    long countByStatus(String status);

    @Query("""
            select coalesce(sum(case when p.period = 'YEARLY' then p.price / 12 else p.price end), 0)
            from Subscription s, Plan p
            where s.planId = p.id and s.status in :statuses and s.provider <> 'PROMO' and p.currency = :currency
            """)
    BigDecimal sumMonthlyRevenue(@Param("statuses") Collection<String> statuses, @Param("currency") String currency);

    Optional<Subscription> findByProviderAndExternalSubId(String provider, String externalSubId);

    List<Subscription> findAllByStatusInAndCurrentPeriodEndBefore(Collection<String> statuses, Instant before);

    boolean existsByUserIdAndStatusInAndCurrentPeriodEndAfter(UUID userId, Collection<String> statuses, Instant after);
}
