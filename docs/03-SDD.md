# 03 --- Software Design Description (SDD)

## 1. Purpose and status

This document describes a target architecture. It is not a claim about
the current repository. Before implementation, the
Architecture/Orchestrator agent MUST inspect existing modules, build
files, dependency versions, conventions and tests, then create an
architecture gap report and ADRs.

## 2. Architecture principles

-   Start with a modular monolith; extract services only when measurable
    scaling or ownership needs justify it.
-   Keep domain logic independent of frameworks.
-   Use explicit module APIs and avoid cross-module table access.
-   Treat synchronization and data integrity as first-class architecture
    concerns.
-   Make every write idempotent where retries are possible.
-   Use outbox/inbox patterns for reliable event delivery.
-   AI is an application capability, not a privileged database actor.
-   Design for observability, privacy and operability from the
    beginning.

## 3. Logical architecture

``` mermaid
flowchart TB
  subgraph Clients
    A[Android]
    I[iOS]
    W[Web Client]
    AD[Admin Console]
  end
  A --> API
  I --> API
  W --> API
  AD --> API
  API[API / BFF Layer]
  API --> APP[Application Layer]
  subgraph Modules[Modular Monolith]
    ID[Identity & Profile]
    GO[Goals & Life Areas]
    WK[Projects & Tasks]
    PL[Planning & Calendar]
    HB[Habits]
    NT[Notes & Reviews]
    AI[AI Orchestration]
    AN[Analytics]
    FI[Finance - later]
    IN[Integrations - later]
    BI[Billing - later]
  end
  APP --> Modules
  Modules --> DB[(PostgreSQL)]
  Modules --> CACHE[(Valkey)]
  Modules --> OBJ[(Object Storage)]
  AI --> LLM[Model Provider Adapter]
  Modules --> OUT[Outbox / Job Worker]
  OUT --> EXT[Push / Email / Calendar Providers]
  API --> OBS[Logs / Metrics / Traces]
```

## 4. Recommended technology boundaries

Verify actual repository choices and supported versions before changing
them.

-   Backend: Java + Spring Boot, modular monolith structure.
-   Persistence: PostgreSQL; pgvector only where semantic retrieval has
    a validated use case.
-   Cache: Valkey or compatible Redis protocol implementation.
-   Mobile: Kotlin Multiplatform and Compose Multiplatform, if current
    codebase confirms this.
-   Local storage: platform-appropriate SQL database abstraction; verify
    encryption and migration support.
-   Admin: existing Angular application if present and maintainable.
-   Object storage: S3-compatible interface; MinIO for self-hosted
    environments if operationally appropriate.
-   Observability: OpenTelemetry instrumentation, metrics backend,
    dashboards and error tracking.
-   Delivery: containerized environments and automated CI/CD.

Do not upgrade major framework versions merely to use the newest
release. Confirm compatibility matrices, plugin support and runtime
support.

## 5. Backend module boundaries

  -----------------------------------------------------------------------
  Module                  Owns                    Exposes
  ----------------------- ----------------------- -----------------------
  identity                users, sessions, auth   identity
                          identities              queries/commands

  profile                 locale, timezone,       profile API
                          preferences             

  goals                   life areas, goals,      goal commands/queries
                          milestones              

  work                    projects, tasks, tags   task/project API

  planning                time blocks, weekly     planning API
                          plans, availability     

  habits                  habit definitions and   habit API
                          occurrences             

  notes                   notes, reflections      note/review API

  ai                      conversations,          proposal API
                          proposals, model        
                          routing, usage          

  analytics               derived metrics and     insights API
                          reports                 

  finance (later)         ledger, budgets,        finance API
                          categories              

  integrations (later)    provider connections    integration API
                          and sync cursors        

  billing (later)         plans, entitlements,    entitlement API
                          invoices/webhooks       
  -----------------------------------------------------------------------

Rules: - A module owns its aggregates and tables. - Other modules call
public application interfaces or consume published events. - Do not use
repository classes from another module. - Avoid shared mutable domain
entities. - Cross-module workflows use application services and explicit
transactions.

## 6. Domain model

Core entities (illustrative; refine with actual code and ADRs):

-   User
-   UserPreference
-   LifeArea
-   Goal
-   GoalRelationship
-   Milestone
-   Project
-   Task
-   TaskDependency
-   TimeBlock
-   AvailabilityRule
-   Habit
-   HabitOccurrence
-   Note
-   Reflection
-   AIConversation
-   AIProposal
-   AuditEvent
-   OutboxEvent
-   Device
-   SyncCursor

Every user-owned entity MUST have an owner/tenant boundary. Use UUID
identifiers; UUIDv7 is an option if supported by chosen libraries and
database design. Do not make time ordering a security property.

### Data conventions

-   UTC instant for events; timezone ID for user scheduling intent.
-   Date-only values for deadlines that are calendar dates, not
    instants.
-   Optimistic version field for concurrent updates.
-   `created_at`, `updated_at`, and where useful `archived_at`.
-   Soft delete only when restore/sync semantics require it; define
    retention and purge separately.
-   Avoid storing derived values as authoritative data.
-   Use database constraints for uniqueness and referential integrity.

## 7. API design

-   Version public APIs, e.g. `/api/v1`.
-   Use OpenAPI as a contract.
-   Use consistent error format with stable machine-readable codes.
-   Validate input at the boundary and again enforce domain invariants.
-   Enforce ownership/authorization in application services.
-   Use cursor pagination for large lists.
-   Support idempotency keys for retryable commands.
-   Use ETags or version fields for optimistic concurrency where
    suitable.

Example endpoints (illustrative): - `POST /api/v1/goals` -
`GET /api/v1/goals?status=active` - `PATCH /api/v1/goals/{goalId}` -
`POST /api/v1/goals/{goalId}/milestones` - `POST /api/v1/tasks` -
`POST /api/v1/tasks/{taskId}/complete` - `POST /api/v1/plans/weekly` -
`POST /api/v1/ai/proposals` -
`POST /api/v1/ai/proposals/{proposalId}/approve` -
`GET /api/v1/sync/changes?cursor=...` - `POST /api/v1/sync/push`

Do not expose internal database entities as API DTOs.

## 8. Offline-first synchronization

### Client write path

1.  User action updates local database in a local transaction.
2.  A pending operation is written to an outbox in the same transaction.
3.  UI reflects local state immediately.
4.  Sync worker sends operations with stable operation ID and
    idempotency key.
5.  Server validates authentication, ownership, schema and version.
6.  Server applies operation once and returns canonical state/version.
7.  Client acknowledges operation and advances cursor.

### Server change path

1.  Domain transaction writes aggregate changes and outbox event
    atomically.
2.  Change feed exposes authorized changes in a stable order.
3.  Client pulls from cursor and applies changes transactionally.
4.  Cursor advances only after successful local application.

### Conflict strategy

Do not use global Last-Write-Wins for all data.

-   Task title/description: optimistic concurrency; conflict UI or
    field-aware merge.
-   Task completion: idempotent state transition with event history.
-   Ordering: stable rank/position strategy with conflict-safe
    rebalance.
-   Goal progress: domain-specific merge; never blindly overwrite
    measured progress.
-   Habit occurrences: unique `(habit_id, occurrence_date)` with
    explicit state transition.
-   Financial ledger (later): append-only entries/compensating entries;
    no LWW balance overwrite.
-   Time blocks: overlapping edits require deterministic conflict
    detection and user resolution where material.

### Sync requirements

-   Duplicate operation delivery is safe.
-   Out-of-order delivery is handled or rejected with a recoverable
    response.
-   Deleted records propagate tombstones until retention expiry.
-   Cursor expiry triggers documented full/partial resync.
-   Sync is resumable after process termination.
-   Server time is authoritative for server events; client timestamps
    are metadata, not trust anchors.
-   Test airplane mode, clock drift, duplicate requests, simultaneous
    devices and large queues.

### Wire contract (added 2026-12-18, audit AUD-003)

-   All timestamps in sync requests and responses are ISO-8601 strings
    in UTC with millisecond precision (`2026-12-18T08:47:22.123Z`).
    Epoch numbers are not accepted on the wire. Clients convert from
    their local epoch-millis storage at the network boundary.
-   A shared contract test (fixture JSON checked by the mobile
    serializer test and the backend `SyncApplyApiTest`) fails if either
    side drifts.
-   Changing the envelope is a contract change and needs Orchestrator
    approval (ADR 0001 amendment).

### Rejected changes (AUD-004)

-   A rejection (`NOT_OWNED`, `DOMAIN_RULE`, validation) is
    deterministic, so it leaves the send queue but is stored in a local
    `sync_rejection` table (change id, entity, entity id, reason,
    payload, time), not only in memory.
-   The user sees the list and can **retry** (re-enqueue after an edit)
    or **discard** (re-fetch the server version and overwrite the local
    row). Until then the row is marked as not synced.

### Scheduling (AUD-007)

-   Triggers: app start, app returns to foreground, network becomes
    available, after a local write (debounced), and periodic background
    work (Android WorkManager with network constraint; iOS
    `BGAppRefreshTask`).
-   A single-flight mutex ensures one `synchronize()` at a time;
    failures retry with exponential backoff and jitter, capped, and reset
    on success.

### Device ownership and account switching (AUD-002, AUD-005)

-   The local database belongs to one user id (`local_data_owner`).
-   On sign-in as a different user: stop sync, delete every user table
    (including outbox, sync state and rejections) inside one database
    transaction, then record the new owner, then start sync. If the
    transaction fails, keep the old owner, keep sync stopped and show
    an error with retry.
-   Required tests: A signs in, writes offline, signs out; B signs in;
    none of A's rows are visible to B or pushed under B's token.
-   New user tables MUST be added to the wipe; a test enumerates the
    Room entities and fails when one is missing.

### Habit occurrences (AUD-006)

Every habit state change writes a sync change in the same local
transaction as the habit row, like tasks do. Target model is one row per
`(habit_id, occurrence_date)` with an explicit state (done, skipped,
missed), replacing the single `doneToday` flag.

## 9. AI architecture

### Components

-   AI Gateway: provider abstraction, auth, quotas and routing.
-   Context Builder: retrieves minimum necessary authorized context.
-   Policy Layer: consent, data categories, prompt-injection defenses
    and allowed tools.
-   Planner: model invocation and structured output.
-   Proposal Validator: schema validation and domain invariant checks.
-   Approval Service: user approval and command creation.
-   Usage Ledger: token/cost/latency/error telemetry.
-   Evaluation Harness: golden datasets, regression tests and human
    review.

### Safe execution

The model MUST NOT have direct database credentials or unrestricted
tools. It emits a typed proposal. The backend validates and stores it.
The user reviews and approves. A domain command executes under the
user's authorization.

### AI reliability

-   Use structured output schemas.
-   Validate every field and reference.
-   Treat retrieved notes and imported content as untrusted input.
-   Defend against prompt injection in user content and external
    integrations.
-   Separate system policy from user content.
-   Log model/version/prompt-template version and proposal outcome
    without logging private text by default.
-   Add model fallbacks and timeouts.
-   Do not claim a task was completed unless confirmed by application
    state.

## 10. Security and privacy

Threat-model: - Broken object-level authorization. - Account takeover
and session theft. - Cross-tenant data leakage. - Admin privilege
abuse. - Secret leakage. - Insecure local storage. - Sync replay and
tampering. - Prompt injection and AI data exfiltration. - Malicious
imports and webhook spoofing. - Backup exposure.

Controls: - TLS everywhere. - Secure password hashing through a proven
library/provider. - Short-lived access tokens and rotated refresh
tokens. - Server-side object ownership checks. - Least privilege service
accounts. - Encryption at rest for sensitive data and managed key
lifecycle. - Mobile secure storage for secrets. - Database encryption
strategy validated on actual target platforms: Android and iOS Room
databases are opened through an encrypted SQLite driver (SQLCipher or
an equivalent vetted library, chosen in an ADR after a KMP/Room
compatibility check); a random 256-bit key is generated on first run
and stored in Android Keystore-backed storage / iOS Keychain
(`AfterFirstUnlockThisDeviceOnly`); existing plain databases are
migrated once, then deleted. On iOS the file lives in Application
Support with file protection, and the backup policy is documented
(AUD-001, AUD-013). - Rate limiting and abuse
detection. - CSRF/CORS protections where relevant. - Audit privileged
actions. - Admin access to private user content disabled by default. -
Export, deletion and retention workflows. - Dependency and container
scanning. - Regular backup restore drills. - Security headers and secure
cookie settings for web.

Never invent custom cryptography. Use vetted libraries and platform
facilities.

## 11. Observability and operations

Required telemetry: - API latency/error rate by route and status
class. - Database pool saturation and slow queries. - Sync queue depth,
age, failures, conflict counts and resyncs. - AI latency, token usage,
cost, acceptance/rejection and validation errors. - Background job
retries and dead-letter count. - Crash-free sessions and app startup
performance. - Subscription webhook failures (when billing exists).

Logs MUST avoid passwords, tokens, raw notes, full AI prompts and
financial transaction details. Use correlation IDs and redaction.

## 12. Testing strategy

-   Domain unit tests for invariants and calculations.
-   Repository integration tests with production-equivalent database
    behavior.
-   API contract tests from OpenAPI.
-   Authorization tests for every user-owned resource.
-   Sync property/chaos tests: duplicate, reorder, delay, retry, clock
    drift.
-   Mobile UI tests for critical flows and offline state.
-   Accessibility tests.
-   AI evaluation tests with deterministic fixtures and schema checks.
-   Load tests for expected launch traffic and burst behavior.
-   Backup restore and deletion verification tests.
-   End-to-end tests for signup → goal → task → offline → sync → review.

## 13. Deployment environments

-   Local: developer setup with safe mock integrations.
-   CI: lint, static analysis, tests, build, dependency scan.
-   Preview: isolated ephemeral or branch environment where feasible.
-   Staging: production-like infrastructure with synthetic data.
-   Production: protected deployment, secrets manager, backups, alerts
    and rollback.

Database migrations MUST be backward-compatible with rolling deployment
where possible: 1. Add nullable/new schema. 2. Deploy code that supports
old and new. 3. Backfill safely. 4. Switch reads/writes. 5. Remove
obsolete schema in a later release.

## 14. Architecture decision records (ADRs)

Create an ADR for: - Modular monolith and module boundaries. - Database
schema and ID strategy. - Offline sync protocol and conflict policy. -
Authentication/session strategy. - AI provider abstraction and data
policy. - Local database encryption. - Calendar integration semantics. -
Subscription and entitlement model (§15). - Data retention, deletion and
export. - Deployment topology and recovery objectives.

Each ADR includes context, options, decision, consequences, status,
owner and date.

## 15. Plans, entitlements and billing

*Added 2026-12-18 (TZ §4A).*

### Current state

-   `billing` module: `Plan` and `Subscription` entities, seeded FREE /
    PREMIUM_MONTHLY / PREMIUM_YEARLY plans with a JSON limits column,
    `/api/v1/billing/plans`, Google Play verify and webhook endpoints.
-   Plan limits (`maxGoals`, `maxHabits`, `maxAccounts`) are seeded but
    not enforced.
-   AI quotas are hardcoded in `AiCoachService.enforceQuota` and read
    `isPremium` from the JWT. The reported `resetAt` is always the next
    local midnight, which is wrong for the monthly and 7-day windows.

### Target

-   One `EntitlementService` (billing module, exposed through
    `BillingApi`) answers `limitFor(userId, feature)` and
    `can(userId, capability)`. Limits come from plan configuration
    (plan JSON or a `plan_feature` table), not from code. AI and every
    other module ask it instead of hardcoding numbers.
-   `GET /api/v1/me/entitlements` returns plan, limits, used amounts and
    the reset time per window. The mobile app shows only this.
-   A `launch.monetization-enabled` flag (default `false`) keeps every
    user on FREE, hides prices and blocks purchase endpoints during
    Free Launch (R0--R2). When it is off, goal/habit/account limits are
    not enforced.
-   Premium state is derived from the server-side subscription record;
    a JWT claim is only a cache and is refreshed on change.
-   Subscription states: TRIAL, ACTIVE, GRACE, EXPIRED, CANCELLED.
    Downgrade never deletes data: over-limit items become read-only.
-   Billing provider abstraction with webhook signature verification,
    idempotent processing, retry and periodic reconciliation; restore
    and cancellation flows; admin view with audit.
