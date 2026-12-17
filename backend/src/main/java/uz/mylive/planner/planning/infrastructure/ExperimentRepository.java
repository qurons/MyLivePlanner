package uz.mylive.planner.planning.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.planning.domain.Experiment;

import java.util.List;
import java.util.UUID;

public interface ExperimentRepository extends JpaRepository<Experiment, UUID> {
    List<Experiment> findAllByUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(UUID userId);
}
