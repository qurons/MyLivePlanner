package uz.mylive.planner.identity.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.identity.domain.UserDevice;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserDeviceRepository extends JpaRepository<UserDevice, UUID> {

    List<UserDevice> findAllByUserIdAndDeletedAtIsNull(UUID userId);

    List<UserDevice> findAllByFcmToken(String fcmToken);

    Optional<UserDevice> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);
}
