package uz.mylive.planner.planning.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.planning.domain.Goal;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GoalRepository extends JpaRepository<Goal, UUID> {
    List<Goal> findAllByUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(UUID userId);
    List<Goal> findAllByUserIdAndParentIdAndDeletedAtIsNull(UUID userId, UUID parentId);
    Optional<Goal> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);
}
