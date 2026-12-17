package uz.mylive.planner.admin.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.admin.domain.AuditLog;

import java.util.List;
import java.util.UUID;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {
    List<AuditLog> findTop100ByOrderByCreatedAtDesc();
}
