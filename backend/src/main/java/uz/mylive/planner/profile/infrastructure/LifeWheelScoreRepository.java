package uz.mylive.planner.profile.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.profile.domain.LifeWheelScore;

import java.util.List;
import java.util.UUID;

public interface LifeWheelScoreRepository extends JpaRepository<LifeWheelScore, UUID> {
    List<LifeWheelScore> findAllByUserIdAndDeletedAtIsNullOrderByAssessedAtDesc(UUID userId);
}
