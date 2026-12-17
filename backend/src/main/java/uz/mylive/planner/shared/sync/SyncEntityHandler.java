package uz.mylive.planner.shared.sync;

import java.util.Set;
import java.util.UUID;

/**
 * Applies device changes pushed through {@code /sync/push} to a module's own tables (ADR-0001).
 * Each module that owns synced entities provides one; the sync module dispatches by entity name.
 */
public interface SyncEntityHandler {

    /** Client entity names this handler owns, e.g. goal, task. */
    Set<String> entities();

    /**
     * Applies one change inside the caller's transaction. Writes go through the module's domain
     * logic, which publishes the canonical state to the change feed.
     *
     * @throws SyncRejectedException when the change cannot be applied
     */
    SyncApplyResult apply(SyncCommand command);

    /** Re-publishes the entity's current server state (or tombstone) so devices converge. */
    void republish(UUID userId, String entity, UUID entityId);
}
