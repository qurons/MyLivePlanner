package uz.mylive.planner.finance.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.finance.domain.SavingsGoal;

import java.util.List;
import java.util.UUID;

public interface SavingsGoalRepository extends JpaRepository<SavingsGoal, UUID> {
    List<SavingsGoal> findAllByUserIdAndDeletedAtIsNullOrderByDueDateAsc(UUID userId);
}
