package uz.mylive.planner.shared.sync;

import java.time.Instant;
import java.util.UUID;

/** One pushed device change, already validated for envelope shape. */
public record SyncCommand(
        UUID userId,
        String entity,
        String op,
        UUID entityId,
        SyncData data,
        Instant clientUpdatedAt
) {
    public boolean isDelete() {
        return "DELETE".equals(op);
    }
}
