package uz.mylive.planner.sync.application;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;
import uz.mylive.planner.shared.sync.*;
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
    static final Set<String> SYNCED_ENTITIES = Set.of("goal", "task", "habit", "account", "transaction", "weekly_review");
    static final Set<String> OPS = Set.of("UPSERT", "DELETE");
    static final int MAX_PAYLOAD_FIELDS = 64;

    private final SyncChangeRepository syncRepo;
    private final ProcessedChangeRepository processedRepo;
    private final ConflictLogRepository conflictRepo;
    private final Map<String, SyncEntityHandler> handlers = new HashMap<>();
    private final TransactionTemplate itemTx;

    public SyncService(
            SyncChangeRepository syncRepo,
            ProcessedChangeRepository processedRepo,
            ConflictLogRepository conflictRepo,
            List<SyncEntityHandler> handlerList,
            PlatformTransactionManager txManager
    ) {
        this.syncRepo = syncRepo;
        this.processedRepo = processedRepo;
        this.conflictRepo = conflictRepo;
        for (SyncEntityHandler h : handlerList) {
            for (String entity : h.entities()) {
                if (handlers.put(entity, h) != null) throw new IllegalStateException("Two sync handlers for " + entity);
            }
        }
        this.itemTx = new TransactionTemplate(txManager);
        this.itemTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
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

    /**
     * Applies device changes to the domain tables (ADR-0001). Each item commits or rolls back on its
     * own, together with its idempotency mark, so one bad item never undoes the rest of the batch.
     */
    public PushResponse push(UUID userId, List<SyncItem> changes) {
        if (changes.size() > MAX_BATCH_SIZE) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Bir paketda maksimal 500 ta oʻzgarish yuboriladi");
        }

        List<UUID> accepted = new ArrayList<>();
        List<Map<String, Object>> rejected = new ArrayList<>();

        for (SyncItem item : changes) {
            if (item.changeId() == null) {
                rejected.add(Map.of("reason", "MISSING_CHANGE_ID"));
                continue;
            }
            String envelopeError = envelopeError(item);
            if (envelopeError != null) {
                rejected.add(Map.of("changeId", item.changeId(), "reason", envelopeError));
                continue;
            }
            String entity = item.entity().trim().toLowerCase();
            String op = item.op() != null ? item.op().toUpperCase() : "UPSERT";
            UUID entityId = UUID.fromString(String.valueOf(item.data().get("id")));
            SyncEntityHandler handler = handlers.get(entity);
            if (handler == null) {
                rejected.add(Map.of("changeId", item.changeId(), "reason", "UNKNOWN_ENTITY"));
                continue;
            }
            SyncCommand command = new SyncCommand(userId, entity, op, entityId, new SyncData(item.data()),
                    plausibleClientTime(item.clientUpdatedAt(), Instant.now()));
            try {
                itemTx.executeWithoutResult(status -> applyOne(item.changeId(), handler, command));
                accepted.add(item.changeId());
            } catch (SyncRejectedException ex) {
                rejected.add(Map.of("changeId", item.changeId(), "reason", ex.reason()));
                if (ex.republish()) {
                    itemTx.executeWithoutResult(status -> handler.republish(userId, entity, entityId));
                }
            } catch (ApiException ex) {
                // A domain rule refused the change, e.g. no exchange rate for the currency.
                rejected.add(Map.of("changeId", item.changeId(), "reason", "DOMAIN_RULE", "code", ex.getErrorCode().name()));
            } catch (DataIntegrityViolationException ex) {
                // A concurrent request delivered the same changeId first.
                if (processedRepo.findById(item.changeId()).filter(p -> userId.equals(p.getUserId())).isPresent()) {
                    accepted.add(item.changeId());
                } else {
                    rejected.add(Map.of("changeId", item.changeId(), "reason", "INVALID_FIELD"));
                }
            }
        }

        long latestSeq = syncRepo.findTopByUserIdOrderByServerSeqDesc(userId)
                .map(SyncChange::getServerSeq)
                .orElse(0L);
        return new PushResponse(accepted, rejected, latestSeq);
    }

    private void applyOne(UUID changeId, SyncEntityHandler handler, SyncCommand cmd) {
        Optional<ProcessedChange> seen = processedRepo.findById(changeId);
        if (seen.isPresent()) {
            if (cmd.userId().equals(seen.get().getUserId())) return; // idempotent redelivery
            // Another account used this id first: never treat it as this user's change.
            throw new SyncRejectedException("DUPLICATE_CHANGE_ID", "changeId already used", false);
        }
        SyncApplyResult result = handler.apply(cmd);
        if (result.outcome() == SyncApplyResult.Outcome.DELETE_WINS) {
            logConflict(cmd, "DELETE_WINS", Map.of("changeId", changeId.toString()));
            handler.republish(cmd.userId(), cmd.entity(), cmd.entityId()); // re-send the tombstone
        } else if (!result.overwritten().isEmpty()) {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("changeId", changeId.toString());
            details.put("previous", result.overwritten());
            logConflict(cmd, "LATER_PUSH_WINS", details);
        }
        markProcessed(changeId, cmd.userId());
    }

    /**
     * clientUpdatedAt is ISO-8601 UTC (ADR-0001, AUD-003). A time more than a day ahead of the server
     * is not trusted: old app versions sent epoch millis as a string, which reads as a year far in the
     * future and would hide every concurrent edit from the conflict log. Such a change is still
     * applied, just without a client time.
     */
    public static Instant plausibleClientTime(Instant clientUpdatedAt, Instant now) {
        if (clientUpdatedAt == null || clientUpdatedAt.isAfter(now.plus(java.time.Duration.ofDays(1)))) return null;
        return clientUpdatedAt;
    }

    private static String envelopeError(SyncItem item) {
        String entity = item.entity() == null ? null : item.entity().trim().toLowerCase();
        if (entity == null || !SYNCED_ENTITIES.contains(entity)) return "UNKNOWN_ENTITY";
        String op = item.op() != null ? item.op().toUpperCase() : "UPSERT";
        if (!OPS.contains(op)) return "UNKNOWN_OP";
        if (item.data() != null && item.data().size() > MAX_PAYLOAD_FIELDS) return "PAYLOAD_TOO_LARGE";
        Object rawId = item.data() != null ? item.data().get("id") : null;
        if (rawId == null) return "MISSING_ENTITY_ID";
        try {
            UUID.fromString(String.valueOf(rawId));
        } catch (IllegalArgumentException ex) {
            return "MISSING_ENTITY_ID";
        }
        return null;
    }

    private void logConflict(SyncCommand cmd, String resolution, Map<String, Object> details) {
        ConflictLog conflict = new ConflictLog();
        conflict.setUserId(cmd.userId());
        conflict.setEntity(cmd.entity());
        conflict.setEntityId(cmd.entityId());
        conflict.setResolution(resolution);
        conflict.setDetails(details);
        conflictRepo.save(conflict);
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
