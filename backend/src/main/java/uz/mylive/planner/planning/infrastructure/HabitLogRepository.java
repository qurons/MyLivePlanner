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
}
