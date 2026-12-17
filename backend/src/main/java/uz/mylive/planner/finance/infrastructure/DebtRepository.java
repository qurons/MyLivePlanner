package uz.mylive.planner.finance.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.finance.domain.Debt;

import java.util.List;
import java.util.UUID;

public interface DebtRepository extends JpaRepository<Debt, UUID> {
    List<Debt> findAllByUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(UUID userId);
}
