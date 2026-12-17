package uz.mylive.planner.admin.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.admin.domain.AdminUser;

import java.util.Optional;
import java.util.UUID;

public interface AdminUserRepository extends JpaRepository<AdminUser, UUID> {
    Optional<AdminUser> findByEmailAndActiveTrue(String email);

    Optional<AdminUser> findByEmailIgnoreCase(String email);

    java.util.List<AdminUser> findAllByOrderByCreatedAtAsc();

    long countByRoleIdAndActiveTrue(UUID roleId);
}
