package uz.mylive.planner.shared.sync;

import java.util.Map;
import java.util.UUID;

/**
 * Published inside the domain transaction whenever a synced aggregate (goal, task, habit, ...) is
 * written through the server, so the sync change feed carries it to the user's devices.
 *
 * @param entity  client entity name: goal, task, habit, account, transaction
 * @param op      UPSERT or DELETE
 * @param payload full canonical state, with the client's field names
 */
public record SyncableChange(UUID userId, String entity, UUID entityId, String op, Map<String, Object> payload) {
}
