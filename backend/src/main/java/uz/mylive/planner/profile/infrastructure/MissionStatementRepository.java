package uz.mylive.planner.profile.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.profile.domain.MissionStatement;

import java.util.Optional;
import java.util.UUID;

public interface MissionStatementRepository extends JpaRepository<MissionStatement, UUID> {
    Optional<MissionStatement> findTopByUserIdAndDeletedAtIsNullOrderByRevisionDesc(UUID userId);
}
