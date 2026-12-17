package uz.mylive.planner.planning.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.planning.domain.OdysseyPlan;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OdysseyPlanRepository extends JpaRepository<OdysseyPlan, UUID> {
    List<OdysseyPlan> findAllByUserIdAndDeletedAtIsNullOrderByVariantAsc(UUID userId);
    Optional<OdysseyPlan> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);
}
