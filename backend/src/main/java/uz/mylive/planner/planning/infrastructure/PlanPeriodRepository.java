package uz.mylive.planner.planning.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.planning.domain.PlanPeriod;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface PlanPeriodRepository extends JpaRepository<PlanPeriod, UUID> {
    Optional<PlanPeriod> findByUserIdAndPeriodTypeAndPeriodStartAndDeletedAtIsNull(
            UUID userId, PlanPeriod.PeriodType periodType, LocalDate periodStart);

    /** Includes a deleted row: (user, type, start) is unique whether deleted or not. */
    Optional<PlanPeriod> findByUserIdAndPeriodTypeAndPeriodStart(
            UUID userId, PlanPeriod.PeriodType periodType, LocalDate periodStart);
}
