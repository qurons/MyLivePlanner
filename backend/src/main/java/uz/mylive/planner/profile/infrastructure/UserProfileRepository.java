package uz.mylive.planner.profile.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.profile.domain.UserProfile;

import java.util.Optional;
import java.util.UUID;

public interface UserProfileRepository extends JpaRepository<UserProfile, UUID> {
    Optional<UserProfile> findByUserIdAndDeletedAtIsNull(UUID userId);
}
