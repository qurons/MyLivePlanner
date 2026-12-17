package uz.mylive.planner.admin.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.admin.domain.AdminRole;

import java.util.Optional;
import java.util.UUID;

public interface AdminRoleRepository extends JpaRepository<AdminRole, UUID> {
    Optional<AdminRole> findByCode(String code);
}
