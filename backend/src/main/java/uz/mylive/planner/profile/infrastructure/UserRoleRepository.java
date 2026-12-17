package uz.mylive.planner.profile.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.profile.domain.UserRole;

import java.util.List;
import java.util.UUID;

public interface UserRoleRepository extends JpaRepository<UserRole, UUID> {
    List<UserRole> findAllByUserIdAndDeletedAtIsNullOrderBySortOrderAsc(UUID userId);
}
