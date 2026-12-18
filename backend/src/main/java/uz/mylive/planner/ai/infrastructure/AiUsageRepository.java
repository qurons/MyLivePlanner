package uz.mylive.planner.ai.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.ai.domain.AiUsage;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AiUsageRepository extends JpaRepository<AiUsage, UUID> {
    long countByUserIdAndFeatureAndCreatedAtAfter(UUID userId, String feature, Instant after);
    long countByUserIdAndFeatureInAndCreatedAtAfter(UUID userId, java.util.Collection<String> features, Instant after);
    List<AiUsage> findAllByCreatedAtAfter(Instant after);

    long countByCreatedAtAfter(Instant after);

    java.util.Optional<AiUsage> findTopByUserIdAndFeatureOrderByCreatedAtDesc(UUID userId, String feature);

    @org.springframework.data.jpa.repository.Query("select coalesce(sum(u.costUsd), 0) from AiUsage u where u.createdAt > :after")
    java.math.BigDecimal sumCostSince(@org.springframework.data.repository.query.Param("after") Instant after);
}
