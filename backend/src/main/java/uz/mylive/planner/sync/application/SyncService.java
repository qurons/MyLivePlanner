package uz.mylive.planner.sync.application;

import org.springframework.data.domain.PageRequest;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;
import uz.mylive.planner.shared.sync.SyncableChange;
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
    /** Entities clients may sync. Anything else is rejected, not stored. */
    static final Set<String> SYNCED_ENTITIES = Set.of("goal", "task", "habit", "account", "transaction");
    static final Set<String> OPS = Set.of("UPSERT", "DELETE");
    static final int MAX_PAYLOAD_FIELDS = 64;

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
            if (item.changeId() == null) {
                rejected.add(Map.of("reason", "MISSING_CHANGE_ID"));
                continue;
            }
            if (processedRepo.existsById(item.changeId())) {
                // Idempotent retry: already processed
                accepted.add(item.changeId());
                continue;
            }

            String entity = item.entity() == null ? null : item.entity().trim().toLowerCase();
            if (entity == null || !SYNCED_ENTITIES.contains(entity)) {
                rejected.add(Map.of("changeId", item.changeId(), "reason", "UNKNOWN_ENTITY"));
                continue;
            }
            String op = item.op() != null ? item.op().toUpperCase() : "UPSERT";
            if (!OPS.contains(op)) {
                rejected.add(Map.of("changeId", item.changeId(), "reason", "UNKNOWN_OP"));
                continue;
            }
            if (item.data() != null && item.data().size() > MAX_PAYLOAD_FIELDS) {
                rejected.add(Map.of("changeId", item.changeId(), "reason", "PAYLOAD_TOO_LARGE"));
                continue;
            }
            Object rawId = item.data() != null ? item.data().get("id") : null;
            UUID entityId;
            try {
                entityId = rawId == null ? null : UUID.fromString(String.valueOf(rawId));
            } catch (IllegalArgumentException ex) {
                entityId = null;
            }
            if (entityId == null) {
                rejected.add(Map.of("changeId", item.changeId(), "reason", "MISSING_ENTITY_ID"));
                continue;
            }

            // Delete wins over stale edit conflict rule (TZ 11.3)
            Optional<SyncChange> lastForEntity = syncRepo.findTopByUserIdAndEntityAndEntityIdOrderByServerSeqDesc(
                    userId, entity, entityId);
            if (lastForEntity.isPresent() && "DELETE".equals(lastForEntity.get().getOp()) && "UPSERT".equals(op)) {
                ConflictLog conflict = new ConflictLog();
                conflict.setUserId(userId);
                conflict.setEntity(entity);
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
            change.setEntity(entity);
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

    /** Server-side writes (REST, AI approvals) join the same per-user change feed, in the same transaction. */
    @EventListener
    @Transactional
    public void onServerChange(SyncableChange event) {
        SyncChange change = new SyncChange();
        change.setUserId(event.userId());
        change.setEntity(event.entity());
        change.setEntityId(event.entityId());
        change.setOp(event.op());
        change.setPayload(event.payload());
        change.setChangedAt(Instant.now());
        syncRepo.save(change);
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
