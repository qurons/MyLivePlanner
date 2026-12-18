package uz.mylive.planner.planning.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.planning.domain.HabitLog;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HabitLogRepository extends JpaRepository<HabitLog, UUID> {
    Optional<HabitLog> findByHabitIdAndLogDateAndDeletedAtIsNull(UUID habitId, LocalDate logDate);
    List<HabitLog> findAllByHabitIdAndDeletedAtIsNullOrderByLogDateDesc(UUID habitId);
    /** Including a soft-deleted row: (habit_id, log_date) is unique, so an undone day is reused. */
    Optional<HabitLog> findByHabitIdAndLogDate(UUID habitId, LocalDate logDate);
    Optional<HabitLog> findFirstByHabitIdAndStatusAndDeletedAtIsNullOrderByLogDateDesc(UUID habitId, HabitLog.Status status);
}
