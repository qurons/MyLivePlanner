package uz.mylive.planner.ai.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.ai.domain.AiUsage;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AiUsageRepository extends JpaRepository<AiUsage, UUID> {
    long countByUserIdAndFeatureAndCreatedAtAfter(UUID userId, String feature, Instant after);
    List<AiUsage> findAllByCreatedAtAfter(Instant after);
}
