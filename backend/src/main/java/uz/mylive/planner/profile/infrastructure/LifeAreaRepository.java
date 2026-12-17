package uz.mylive.planner.profile.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.profile.domain.LifeArea;

import java.util.List;
import java.util.UUID;

public interface LifeAreaRepository extends JpaRepository<LifeArea, UUID> {
    List<LifeArea> findAllByUserIdAndDeletedAtIsNullOrderBySortOrderAsc(UUID userId);
}
