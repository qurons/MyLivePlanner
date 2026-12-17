package uz.mylive.planner.sync.application;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;
import uz.mylive.planner.sync.domain.ConflictLog;
import uz.mylive.planner.sync.domain.ProcessedChange;
import uz.mylive.planner.sync.domain.SyncChange;
import uz.mylive.planner.sync.infrastructure.ConflictLogRepository;
import uz.mylive.planner.sync.infrastructure.ProcessedChangeRepository;
import uz.mylive.planner.sync.infrastructure.SyncChangeRepository;

import java.time.Instant;
import java.util.*;

@Service
public class SyncService {

    private static final int MAX_BATCH_SIZE = 500;

    private final SyncChangeRepository syncRepo;
    private final ProcessedChangeRepository processedRepo;
    private final ConflictLogRepository conflictRepo;

    public SyncService(
            SyncChangeRepository syncRepo,
            ProcessedChangeRepository processedRepo,
            ConflictLogRepository conflictRepo
    ) {
        this.syncRepo = syncRepo;
        this.processedRepo = processedRepo;
        this.conflictRepo = conflictRepo;
    }

    public record SyncItem(
            UUID changeId,
            String entity,
            String op,
            Instant clientUpdatedAt,
            Map<String, Object> data
    ) {}

    public record PushResponse(List<UUID> accepted, List<Map<String, Object>> rejected, long serverSeq) {}

    public record PullResponse(List<SyncChange> changes, long nextCursor) {}

    @Transactional
    public PushResponse push(UUID userId, List<SyncItem> changes) {
        if (changes.size() > MAX_BATCH_SIZE) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Bir paketda maksimal 500 ta oʻzgarish yuboriladi");
        }

        List<UUID> accepted = new ArrayList<>();
        List<Map<String, Object>> rejected = new ArrayList<>();
        long latestSeq = syncRepo.findTopByUserIdOrderByServerSeqDesc(userId)
                .map(SyncChange::getServerSeq)
                .orElse(0L);

        for (SyncItem item : changes) {
            if (processedRepo.existsById(item.changeId())) {
                // Idempotent retry: already processed
                accepted.add(item.changeId());
                continue;
            }

            Object rawId = item.data() != null ? item.data().get("id") : null;
            if (rawId == null) {
                rejected.add(Map.of("changeId", item.changeId(), "reason", "MISSING_ENTITY_ID"));
                continue;
            }
            UUID entityId = UUID.fromString(String.valueOf(rawId));
            String op = item.op() != null ? item.op().toUpperCase() : "UPSERT";

            // Delete wins over stale edit conflict rule (TZ 11.3)
            Optional<SyncChange> lastForEntity = syncRepo.findTopByUserIdAndEntityAndEntityIdOrderByServerSeqDesc(
                    userId, item.entity(), entityId);
            if (lastForEntity.isPresent() && "DELETE".equals(lastForEntity.get().getOp()) && "UPSERT".equals(op)) {
                ConflictLog conflict = new ConflictLog();
                conflict.setUserId(userId);
                conflict.setEntity(item.entity());
                conflict.setEntityId(entityId);
                conflict.setResolution("DELETE_WINS");
                conflict.setDetails(Map.of("changeId", item.changeId().toString()));
                conflictRepo.save(conflict);

                markProcessed(item.changeId(), userId);
                accepted.add(item.changeId());
                continue;
            }

            SyncChange change = new SyncChange();
            change.setUserId(userId);
            change.setEntity(item.entity());
            change.setEntityId(entityId);
            change.setOp(op);
            change.setPayload(item.data());
            change.setChangedAt(Instant.now());
            SyncChange saved = syncRepo.save(change);
            latestSeq = saved.getServerSeq();

            markProcessed(item.changeId(), userId);
            accepted.add(item.changeId());
        }

        return new PushResponse(accepted, rejected, latestSeq);
    }

    public PullResponse pull(UUID userId, long cursor, int limit) {
        int clamped = Math.min(500, Math.max(1, limit));
        List<SyncChange> items = syncRepo.findByUserIdAndServerSeqGreaterThanOrderByServerSeqAsc(
                userId, cursor, PageRequest.of(0, clamped));
        long nextCursor = items.isEmpty() ? cursor : items.get(items.size() - 1).getServerSeq();
        return new PullResponse(items, nextCursor);
    }

    private void markProcessed(UUID changeId, UUID userId) {
        ProcessedChange pc = new ProcessedChange();
        pc.setChangeId(changeId);
        pc.setUserId(userId);
        processedRepo.save(pc);
    }
}
