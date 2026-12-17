package uz.mylive.planner.billing.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.billing.domain.Plan;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PlanRepository extends JpaRepository<Plan, UUID> {
    List<Plan> findAllByActiveTrueOrderByPriceAsc();
    Optional<Plan> findByCode(String code);
}
