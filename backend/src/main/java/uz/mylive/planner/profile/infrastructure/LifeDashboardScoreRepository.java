package uz.mylive.planner.profile.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.profile.domain.LifeDashboardScore;

import java.util.List;
import java.util.UUID;

public interface LifeDashboardScoreRepository extends JpaRepository<LifeDashboardScore, UUID> {
    List<LifeDashboardScore> findAllByUserIdAndDeletedAtIsNullOrderByAssessedAtDesc(UUID userId);
}
