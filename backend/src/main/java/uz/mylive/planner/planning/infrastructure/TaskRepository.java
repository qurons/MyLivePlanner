package uz.mylive.planner.planning.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.planning.domain.Task;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID> {
    List<Task> findAllByUserIdAndDeletedAtIsNullOrderByDueDateAscSortOrderAsc(UUID userId);
    List<Task> findAllByUserIdAndDueDateBetweenAndDeletedAtIsNullOrderByDueDateAscStartTimeAsc(
            UUID userId, LocalDate from, LocalDate to);
    List<Task> findAllByGoalIdAndDeletedAtIsNull(UUID goalId);
    List<Task> findAllByUserIdAndGoalIdInAndDeletedAtIsNull(UUID userId, java.util.Collection<UUID> goalIds);
    Optional<Task> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);
}
