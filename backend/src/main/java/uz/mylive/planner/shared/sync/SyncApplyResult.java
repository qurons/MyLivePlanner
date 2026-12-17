package uz.mylive.planner.shared.sync;

import java.util.Map;

/**
 * @param overwritten previous server values of text fields that this push replaced although the
 *                    server copy changed after the device's edit; kept in the conflict log so the
 *                    edit is not lost silently (ADR-0001, open point option a)
 */
public record SyncApplyResult(Outcome outcome, Map<String, Object> overwritten) {

    public enum Outcome { APPLIED, NOOP, DELETE_WINS }

    public static SyncApplyResult applied() { return new SyncApplyResult(Outcome.APPLIED, Map.of()); }
    public static SyncApplyResult applied(Map<String, Object> overwritten) { return new SyncApplyResult(Outcome.APPLIED, overwritten); }
    public static SyncApplyResult noop() { return new SyncApplyResult(Outcome.NOOP, Map.of()); }
    public static SyncApplyResult deleteWins() { return new SyncApplyResult(Outcome.DELETE_WINS, Map.of()); }
}
