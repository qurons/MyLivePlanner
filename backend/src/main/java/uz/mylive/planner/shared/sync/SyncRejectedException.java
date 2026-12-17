package uz.mylive.planner.shared.sync;

/** A pushed change that cannot be applied. The reason is returned to the device. */
public class SyncRejectedException extends RuntimeException {

    private final String reason;
    private final boolean republish;

    public SyncRejectedException(String reason, String detail, boolean republish) {
        super(reason + ": " + detail);
        this.reason = reason;
        this.republish = republish;
    }

    public static SyncRejectedException invalidField(String field) {
        return new SyncRejectedException("INVALID_FIELD", field, false);
    }

    public static SyncRejectedException notOwned() {
        return new SyncRejectedException("NOT_OWNED", "entity belongs to another user", false);
    }

    public static SyncRejectedException missingReference(String field) {
        return new SyncRejectedException("MISSING_REFERENCE", field, false);
    }

    public static SyncRejectedException immutable() {
        return new SyncRejectedException("IMMUTABLE_ENTRY", "ledger entries cannot be edited", true);
    }

    public String reason() { return reason; }

    /** True when the server kept its own state and should re-publish it to the device. */
    public boolean republish() { return republish; }
}
