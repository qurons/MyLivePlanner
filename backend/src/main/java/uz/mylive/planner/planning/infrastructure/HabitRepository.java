package uz.mylive.planner.planning.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.planning.domain.Habit;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HabitRepository extends JpaRepository<Habit, UUID> {
    List<Habit> findAllByUserIdAndDeletedAtIsNullAndArchivedFalseOrderByCreatedAtAsc(UUID userId);
    Optional<Habit> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);
}
