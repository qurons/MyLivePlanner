package uz.mylive.planner.planning.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.planning.domain.Vision;

import java.util.List;
import java.util.UUID;

public interface VisionRepository extends JpaRepository<Vision, UUID> {
    List<Vision> findAllByUserIdAndDeletedAtIsNullOrderByHorizonYearAsc(UUID userId);
}
