package uz.mylive.planner.sync.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.sync.domain.ConflictLog;

import java.util.UUID;

public interface ConflictLogRepository extends JpaRepository<ConflictLog, UUID> {
}
