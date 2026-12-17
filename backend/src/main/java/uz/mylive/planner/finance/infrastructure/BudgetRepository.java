package uz.mylive.planner.finance.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.finance.domain.Budget;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BudgetRepository extends JpaRepository<Budget, UUID> {
    List<Budget> findAllByUserIdAndPeriodMonthAndDeletedAtIsNull(UUID userId, String periodMonth);
    Optional<Budget> findByUserIdAndCategoryIdAndPeriodMonthAndDeletedAtIsNull(
            UUID userId, UUID categoryId, String periodMonth);
}
