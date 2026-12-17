package uz.mylive.planner.planning.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.planning.domain.GoalCheckin;

import java.util.List;
import java.util.UUID;

public interface GoalCheckinRepository extends JpaRepository<GoalCheckin, UUID> {
    List<GoalCheckin> findAllByGoalIdAndDeletedAtIsNullOrderByCheckedAtDesc(UUID goalId);
}
