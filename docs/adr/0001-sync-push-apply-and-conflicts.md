# ADR-0001: Applying pushed device changes and resolving conflicts

- Status: Proposed (implemented behind the existing `/api/v1/sync/push` contract; awaiting Orchestrator acceptance)
- Date: 2026-12-18
- Relates to: SDD §8 (offline-first synchronization), backlog MLP-0703, MLP-0706, MLP-0707

## Context

Until now `POST /sync/push` stored each device change in `sync_changes` and relayed it to the
user's other devices, but never wrote it to the domain tables (`goals`, `tasks`, `habits`,
`accounts`, `transactions`). The web, the AI coach, and the server analytics therefore never saw
offline edits. SDD §8 forbids a global last-write-wins policy and asks for per-entity rules.

## Decision

### Envelope (unchanged, backward compatible)

`{changeId, entity, op: UPSERT|DELETE, clientUpdatedAt, data}`. `data.id` is the entity id,
generated on the device (UUIDv7). `data` carries only the fields the device changed (a patch).
The response is still `{accepted, rejected[{changeId, reason}], serverSeq}`.

`clientUpdatedAt` is ISO-8601 in UTC, e.g. `2026-12-18T08:47:33.123Z` (AUD-003). The server ignores
a time more than a day ahead of its own clock: app versions before AUD-003 sent epoch millis as a
string, which Jackson reads as epoch seconds (a year far in the future). Such an item is applied
without a client time.

### Server processing

1. Each item runs in its own database transaction, so one bad item never rolls back the batch.
2. `changeId` is recorded in `processed_changes` in the same transaction as the domain write,
   so redelivery is a no-op (idempotency).
3. The item is applied through the owning module's domain service. The domain write publishes the
   **canonical** state to the change feed, not the raw device payload. Other devices therefore
   see server-derived fields (progress, balance, streaks) correctly.
4. An id that belongs to another user is rejected with `NOT_OWNED` and never revealed.
5. Rejected items are not marked processed. When the server keeps its own state, it re-publishes
   the canonical state to the feed, so the device converges on its next pull.

### Per-entity rules

| Entity | Rule |
|---|---|
| Any | **Delete wins** over a later stale edit. The edit is accepted, logged in `conflict_log` (`DELETE_WINS`), and the tombstone is re-published. A DELETE of an unknown id is an accepted no-op. |
| Goal | Field-aware patch for `title`, `why`, `level`, `parentId`, `metricType`, `startValue`, `targetValue`, `dueDate`, `status`. `progress` is server-computed and ignored. A changed `currentValue` is recorded as a **check-in** (history kept), never as a blind overwrite. |
| Task | Field-aware patch for `title`, `notes`, `goalId`, `dueDate`, `startTime`, `durationMin`, `quadrant`, `isBigRock`, `isMit`. `status` is an idempotent state transition: DONE sets `completedAt` once, and leaving DONE clears it. |
| Habit | Field-aware patch for definition fields (`title`, `identityStatement`, `minimalVersion`, `cueTime`, `cuePlace`, `goalId`). Streaks are server-computed and ignored. A **check-in** rides on the habit UPSERT as `checkinDate` (`yyyy-MM-dd`, the device's day) and `checkinDone` (default true): it sets or takes back that day's `habit_logs` row (unique per `(habit_id, log_date)`), then the streaks are recomputed. The feed's habit payload carries `lastDoneDate`, from which a device derives "done today" (AUD-006). |
| Account | Patch for `name`, `type`, `archived`. `currency` is fixed at creation. `balance` is derived from the ledger and ignored. |
| Weekly review | Entity `weekly_review` (AUD-010), stored as the review of a `WEEK` plan period. One row per user and ISO week: `weekStart` (a Monday, `YYYY-MM-DD`) is required on create and cannot change. A push under a new id for a week that already has a row is applied to that row, and the feed publishes it with the row's id and `weekStart`, so devices re-key to it (the device keys its local row by `weekStart`). Field-aware patch for `lesson`, `influenceStep` (text) and `physical`, `mental`, `social`, `spiritual` (booleans); other keys of the server's review map are kept. Saving through `PUT /plans/WEEK/{date}` publishes the same change. |
| Transaction | **Append-only ledger.** UPSERT of a new id creates the entry and updates the balance. UPSERT of an existing id with the same content is a no-op; with different content it is rejected (`IMMUTABLE_ENTRY`): the device must post a compensating entry. DELETE soft-deletes the entry and reverses its balance effect. |

Money fields (`amount`, `balance`) are decimals with two fraction digits. Devices send them as
decimal text (`"125000.50"`) so no binary floating point is involved; the server also accepts JSON
numbers, and publishes them as JSON numbers that devices read straight into exact minor units.

### Rejection reasons

`MISSING_CHANGE_ID`, `UNKNOWN_ENTITY`, `UNKNOWN_OP`, `MISSING_ENTITY_ID`, `PAYLOAD_TOO_LARGE`,
`NOT_OWNED`, `INVALID_FIELD`, `MISSING_REFERENCE`, `IMMUTABLE_ENTRY`, `DUPLICATE_CHANGE_ID` (another account already used the id), `DOMAIN_RULE` (a domain check refused it, with its error `code`). A device keeps a rejected item in its
outbox marked `REJECTED` with its reason, out of the push queue, so it survives a restart and the user
can send it again (e.g. after the cause went away) or discard it (AUD-004). A newer local change to
the same record replaces it. Pulls are not held back by rejected items, so the canonical state still
arrives.

## Consequences

- Two devices editing **different** fields of a task merge cleanly. Two devices editing the **same**
  text field still resolve to the later push. This is the open point below.
- Server-derived values (progress, balances, streaks) can no longer be corrupted by a device.

## Open point for acceptance

Same-field concurrent text edits. Options: (a) later push wins, previous value kept in
`conflict_log` for a future "restore" action (current behavior); (b) the device sends
`baseVersion`, and a stale edit is rejected with `CONFLICT` and shown in a conflict UI.
Option (b) needs the device to store server versions and a conflict screen. Recommendation:
(a) now, (b) with the conflict UI (MLP-0709).
