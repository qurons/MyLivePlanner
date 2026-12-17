package uz.mylive.planner.sync.infrastructure;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.sync.domain.SyncChange;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SyncChangeRepository extends JpaRepository<SyncChange, Long> {
    List<SyncChange> findByUserIdAndServerSeqGreaterThanOrderByServerSeqAsc(UUID userId, Long cursor, Pageable pageable);
    Optional<SyncChange> findTopByUserIdOrderByServerSeqDesc(UUID userId);
    Optional<SyncChange> findTopByUserIdAndEntityAndEntityIdOrderByServerSeqDesc(UUID userId, String entity, UUID entityId);
}
