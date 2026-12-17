package uz.mylive.planner.planning.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.planning.domain.PlanPeriod;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface PlanPeriodRepository extends JpaRepository<PlanPeriod, UUID> {
    Optional<PlanPeriod> findByUserIdAndPeriodTypeAndPeriodStartAndDeletedAtIsNull(
            UUID userId, PlanPeriod.PeriodType periodType, LocalDate periodStart);
}
