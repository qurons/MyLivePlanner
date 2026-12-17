package uz.mylive.planner.sync.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.sync.domain.ProcessedChange;

import java.util.UUID;

public interface ProcessedChangeRepository extends JpaRepository<ProcessedChange, UUID> {
}
