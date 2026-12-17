package uz.mylive.planner.planning.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.planning.domain.HabitAuditItem;

import java.util.List;
import java.util.UUID;

public interface HabitAuditItemRepository extends JpaRepository<HabitAuditItem, UUID> {
    List<HabitAuditItem> findAllByUserIdAndDeletedAtIsNullOrderByCreatedAtAsc(UUID userId);
}
