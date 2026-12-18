# 01 --- Product Requirements / Technical Assignment (TZ)

**Product:** MyLivePlanner\
**Category:** Global personal life-planning and execution platform\
**Product promise:** Turn meaningful life goals into realistic daily
actions, learn from outcomes, and continuously adapt the plan.\
**Primary positioning:** Goal-to-Action Intelligence Platform\
**Tagline candidate:** Your Life. Your Goals. Your Progress.

------------------------------------------------------------------------

## 1. Executive summary

MyLivePlanner helps an individual connect long-term direction with
day-to-day execution. It combines goals, projects, tasks, calendar
planning, habits, reflection, personal analytics, optional personal
finance tracking, and an AI assistant within one coherent experience.

The product MUST avoid becoming an overloaded collection of unrelated
mini-apps. Every module must contribute to this core loop:

1.  Define an outcome.
2.  Break it into measurable milestones.
3.  Translate milestones into projects and actions.
4.  Schedule realistic work.
5.  Execute and record outcomes.
6.  Review progress and obstacles.
7.  Adapt the next plan.

The product is not a medical, mental-health, investment, tax, or
regulated financial-advice service. AI output is informational and
planning-oriented.

## 2. Vision, mission and product principles

### Vision

Make effective life planning accessible, understandable, and adaptable
for people across countries, cultures, devices, and life circumstances.

### Mission

Reduce the gap between what people want to achieve and what they
actually do by connecting goals, time, habits, and reflection.

### Principles

-   Outcome before feature count.
-   Calm, focused UX; avoid unnecessary gamification and notification
    pressure.
-   User owns their data and controls AI access.
-   Offline-capable core workflows.
-   Privacy and security by design.
-   Accessible and international by default.
-   AI proposes; user remains in control.
-   Transparent calculations and explainable recommendations.
-   No dark patterns or deceptive subscription flows.

## 3. Target users and jobs-to-be-done

### Primary segments

1.  **Self-directed learners:** turn learning goals into sustainable
    weekly routines.
2.  **Professionals and creators:** coordinate projects, priorities, and
    personal goals.
3.  **People building new habits:** establish routines and review
    consistency without shame-based mechanics.
4.  **Life organizers:** coordinate multiple life domains in one
    understandable system.
5.  **Families/partners (later phase):** share selected goals and plans
    with explicit permissions.

### Jobs-to-be-done

-   When I have a long-term goal, help me turn it into achievable next
    steps.
-   When my week changes, help me adjust my plan without rebuilding
    everything.
-   When I fall behind, help me understand the cause and recover
    realistically.
-   When I review my progress, show meaningful trends rather than vanity
    metrics.
-   When I use multiple devices, keep my data consistent and available
    offline.

## 4. Product scope

### MVP --- must-have

-   Account creation, sign-in, session management, profile and
    preferences.
-   Onboarding that can be completed quickly and progressively.
-   Life areas and goals with measurable outcomes, deadlines, milestones
    and status.
-   Projects and tasks linked to goals.
-   Today view and weekly planning.
-   Basic calendar/time-block representation.
-   Habit/routine tracking with flexible schedules.
-   Notes and lightweight reflection.
-   Offline-capable local data for core workflows.
-   Reliable synchronization with conflict handling.
-   Basic analytics: goal progress, task completion, habit consistency.
-   AI-assisted goal decomposition and plan suggestions, always
    reviewable before application.
-   Data export and account deletion workflows.
-   Accessibility, localization foundations, crash/error reporting and
    product analytics with consent.

### Post-MVP

-   Advanced AI scheduling and replanning.
-   Calendar provider integrations (Google, Microsoft, Apple where
    supported).
-   Personal finance tracking: manual transactions, categories, budgets,
    savings goals, CSV import/export.
-   Advanced life analytics and weekly review.
-   Shared goals and accountability partners.
-   Family workspace.
-   Additional integrations and automation.
-   Premium subscriptions and entitlement management (not before R3;
    see §4A).

### Explicitly out of scope for initial MVP

-   Bank credential collection or screen scraping.
-   Automated payments, money transfers, trading or investment
    recommendations.
-   Medical or mental-health diagnosis/treatment.
-   Public social feed or open messaging network.
-   Complex enterprise project management.
-   AI making irreversible changes without user approval.
-   Multi-region active-active deployment before measured need.

## 4A. Launch and monetization strategy

*Added 2026-12-18 from the external audit and Free Launch plan; code
status of each audit item is in
`agent-reports/2026-12-18-external-audit-verification.md`.*

### 4A.1 Decision

MyLivePlanner launches **free**. The first public releases exist to
prove that the product solves the user's problem, to measure activation
and retention, to make core flows and user data safe, and to learn which
advanced capabilities people would pay for. Revenue is not a goal of
R0--R2.

A **Free + Premium (freemium)** model follows later (R3+). Premium MUST
add clear extra value; it MUST NOT make the free product artificially
unusable. Planning, tasks, habits, goals and access to one's own data
stay free.

### 4A.2 Free Launch scope

  -----------------------------------------------------------------------------
  Module                     Free Launch                 Note
  -------------------------- --------------------------- ----------------------
  Sign-up and profile        Free                        Locale, timezone,
                                                         date/time, currency

  Today, Planner, Tasks      Free                        Daily/weekly plan,
                                                         calendar view

  Goals, milestones          Free, no practical limit

  Habits and check-ins       Free, no practical limit

  Notes / reflection         Free                        Incl. weekly review

  Offline mode and sync      Free                        All own devices

  Basic insights             Free                        Goal/task/habit
                                                         progress

  Data export, account       Free, always                Never behind a paywall
  deletion

  Finance                    Free, or hidden until       Never show placeholder
                             figures are correct         money as real figures

  AI Coach                   Free with a visible daily   Real provider cost per
                             quota                       request

  Advanced AI / replanning   Free beta or later Premium  Price after demand is
                                                         measured

  External calendars,        Later release               Premium candidates
  shared goals / family
  -----------------------------------------------------------------------------

### 4A.3 Free Launch requirements

-   `FR-FREE-001`: During R0--R2 every user is on the FREE plan; no
    payment screen, price, upgrade banner or paywall is shown in the
    mobile app.
-   `FR-FREE-002`: Goal, habit and account limits seeded for the FREE
    plan (`maxGoals: 3`, `maxHabits: 5`, `maxAccounts: 2`) MUST NOT be
    enforced during Free Launch. If a limit is ever needed it MUST be
    high enough not to get in the way of normal use.
-   `FR-FREE-003`: AI keeps a daily quota. The app MUST show the quota,
    what is used, and the correct reset time for each window (daily,
    7-day, monthly), plus a non-AI way to do the same thing.
-   `FR-FREE-004`: All plan limits and AI quotas MUST come from one
    backend entitlement service; the mobile app only displays what the
    server returns and never hardcodes limits.
-   `FR-FREE-005`: Product analytics during Free Launch MUST be
    aggregate, consent-aware and MUST NOT include task text, goal names,
    notes or financial transaction content (see §10.2).

### 4A.4 Freemium principles (R3+)

1.  **Core utility free:** the core planning loop is never tied to
    payment.
2.  **No data hostage:** after Premium ends the user can still view and
    export all of their data.
3.  **Transparent limits:** limits, reset times, price and billing
    period are shown before purchase.
4.  **No dark patterns:** no hidden subscriptions, accidental purchases,
    hard cancellation or fake countdowns.
5.  **Graceful downgrade:** Premium-only features become read-only or
    limited; user data is never deleted.
6.  **Server-side enforcement:** entitlements are checked on the
    backend, not only in the UI.
7.  **Cost-aware AI:** AI limits reflect user value and provider cost.

  -----------------------------------------------------------------------
  Capability                Free                    Premium (candidate)
  ------------------------- ----------------------- ---------------------
  Tasks, Today, Planner     Full                    Full

  Goals, Habits             Full core use           Deeper management and
                                                    analysis

  Offline and sync          Yes                     Yes

  Basic insights            Yes                     Yes

  Advanced analytics        Basic                   Trends, period
                                                    comparison

  AI Coach                  Daily/monthly quota     Higher quota, advanced
                                                    tools

  AI weekly planning        Limited                 Extended planning and
                                                    replanning

  Calendar integrations     None or one             Several

  Data export               Basic formats           More formats,
                                                    scheduled export

  Shared goals / family     No                      Yes

  Templates                 Basic                   Premium templates and
                                                    workflows
  -----------------------------------------------------------------------

The seeded prices (Premium Monthly 29 000 UZS, Yearly 249 000 UZS in
`V5__ai_sync_billing_admin_analytics.sql`) are placeholders, not a
market-validated price. They are not shown to users before R3 and are
revisited from interviews, conversion tests, AI cost and willingness to
pay.

## 5. Product information architecture

Primary navigation (final labels may vary by platform): 1. **Today** ---
today's priorities, schedule, quick capture and progress. 2. **Plan**
--- week, calendar, tasks and projects. 3. **Goals** --- life areas,
outcomes, milestones and goal tree. 4. **Habits** --- routines,
schedules and consistency. 5. **Insights** --- reviews and personal
analytics. 6. **AI Coach** --- conversational planning and proposed
actions. 7. **Profile / Settings** --- account, privacy, integrations,
subscription and preferences.

Finance is introduced as a distinct module after MVP validation. It must
not dominate the core navigation before users demonstrate demand.

## 6. Functional requirements

### 6.1 Identity and profile

-   `FR-ID-001`: Users MUST be able to register and authenticate through
    supported providers.
-   `FR-ID-002`: Users MUST be able to manage profile, locale, timezone,
    week start, date/time format and currency preference.
-   `FR-ID-003`: Sessions MUST support secure refresh, revocation and
    sign-out from devices.
-   `FR-ID-004`: Account recovery MUST not reveal whether an email
    address exists.
-   `FR-ID-005`: Users MUST be able to export their data and request
    account deletion.
-   `FR-ID-006`: Local data on a device belongs to exactly one account.
    When a different account signs in, the previous account's local
    data MUST be removed in one transaction before anything is shown or
    synced. If removal fails, the new owner MUST NOT be recorded, sync
    MUST NOT start, and the user MUST see an error with a retry.

### 6.2 Onboarding

-   `FR-ONB-001`: Onboarding MUST be progressive; users can skip
    nonessential questions.
-   `FR-ONB-002`: A user MUST be able to create a first goal without
    completing every profile field.
-   `FR-ONB-003`: The system SHOULD offer optional templates by goal
    category.
-   `FR-ONB-004`: The system MUST explain why requested personal data is
    needed.
-   `FR-ONB-005`: Onboarding completion and first-value events MUST be
    measurable with privacy-aware analytics.

### 6.3 Goals and milestones

-   `FR-GOAL-001`: Users MUST create, edit, archive and delete goals.
-   `FR-GOAL-002`: A goal MAY belong to a life area and MAY have a
    parent goal.
-   `FR-GOAL-003`: A goal MUST support title, description, desired
    outcome, start date, target date, status and optional measurement.
-   `FR-GOAL-004`: Goals SHOULD support milestones with measurable
    completion criteria.
-   `FR-GOAL-005`: Progress MUST be derived from explicit progress
    rules; arbitrary percentages must be labelled as user-entered.
-   `FR-GOAL-006`: Users MUST see linked projects, tasks and habits.
-   `FR-GOAL-007`: Circular parent-child goal relationships MUST be
    rejected.
-   `FR-GOAL-008`: Changes to goal structure MUST be auditable and
    sync-safe.

### 6.4 Projects and tasks

-   `FR-TASK-001`: Users MUST capture a task quickly with a title.
-   `FR-TASK-002`: Tasks SHOULD support description, due date, priority,
    estimate, status, recurrence, tags and links to goals/projects.
-   `FR-TASK-003`: Tasks MUST support completion, reopening, archive and
    delete.
-   `FR-TASK-004`: Recurring tasks MUST have explicit recurrence
    semantics and stable instance identity.
-   `FR-TASK-005`: Bulk operations SHOULD be supported after MVP.
-   `FR-TASK-006`: Task ordering MUST be deterministic across devices.
-   `FR-TASK-007`: The system MUST distinguish due date from scheduled
    time block.

### 6.5 Daily and weekly planning

-   `FR-PLAN-001`: Today view MUST show dated tasks, scheduled blocks
    and user-selected priorities.
-   `FR-PLAN-002`: Users MUST be able to move tasks between dates.
-   `FR-PLAN-003`: Weekly planning MUST show available capacity and
    planned workload.
-   `FR-PLAN-004`: The system SHOULD warn when estimated workload
    exceeds available time.
-   `FR-PLAN-005`: Users MUST be able to mark a task as unscheduled
    without losing its due date.
-   `FR-PLAN-006`: Replanning MUST preserve completed work and task
    history.
-   `FR-PLAN-007`: Calendar display MUST respect the user's timezone and
    locale.
-   `FR-PLAN-008`: Smart scheduling MUST be advisory until user confirms
    the proposed schedule.

### 6.6 Habits and routines

-   `FR-HAB-001`: Users MUST create habits with a target cadence.
-   `FR-HAB-002`: Habits MUST support flexible schedules, not only daily
    streaks.
-   `FR-HAB-003`: Users MUST record completion, skip, pause and missed
    occurrences distinctly.
-   `FR-HAB-004`: Analytics MUST avoid shaming language and misleading
    streak calculations.
-   `FR-HAB-005`: Users MUST be able to edit or delete habit history
    subject to audit policy.
-   `FR-HAB-006`: Every habit check-in, undo, skip or pause MUST reach
    the sync outbox and appear on the user's other devices.

### 6.7 Notes and reflection

-   `FR-NOTE-001`: Users SHOULD capture notes linked to goals, tasks or
    dates.
-   `FR-REV-001`: Users SHOULD complete optional daily and weekly
    reflections.
-   `FR-REV-002`: Review prompts MUST be configurable and skippable.
-   `FR-REV-003`: Insights MUST distinguish recorded facts from
    AI-generated interpretations.
-   `FR-REV-004`: A saved weekly review MUST be persisted and synced; it
    MUST still be there after the app restarts or on another device.

### 6.8 AI Coach

-   `FR-AI-001`: AI MUST support natural-language capture and goal
    decomposition.
-   `FR-AI-002`: AI MUST retrieve only data the current user is
    authorized to access.
-   `FR-AI-003`: AI MUST present proposed changes as a preview with
    explicit user approval.
-   `FR-AI-004`: AI MUST explain the source context behind material
    recommendations.
-   `FR-AI-005`: Users MUST be able to disable AI access to selected
    data categories.
-   `FR-AI-006`: AI MUST not fabricate completed tasks, financial facts
    or user history.
-   `FR-AI-007`: AI MUST handle uncertainty by asking for clarification
    or offering a conservative proposal.
-   `FR-AI-008`: AI MUST have per-user usage limits, cost telemetry and
    abuse protection.
-   `FR-AI-009`: AI conversation retention and deletion MUST be
    documented and configurable where legally required.
-   `FR-AI-010`: AI MUST not execute financial transactions or other
    high-impact external actions.

### 6.9 Insights and analytics

-   `FR-INS-001`: Users MUST see goal and task progress over time.
-   `FR-INS-002`: Habit analytics MUST use clearly defined denominators
    and date ranges.
-   `FR-INS-003`: The system SHOULD provide a weekly review summary.
-   `FR-INS-004`: Users MUST be able to inspect how a metric is
    calculated.
-   `FR-INS-005`: Product analytics MUST be consent-aware and avoid
    collecting note contents or sensitive free text by default.
-   `FR-INS-006`: Weekly metrics (e.g. Q2 share) MUST be computed only
    over the selected week's date range.
-   `FR-INS-007`: A screen MUST NOT show sample or placeholder numbers
    as if they were the user's data. With no data, show an empty state
    or `—`.

### 6.10 Finance --- post-MVP

-   `FR-FIN-001`: Manual income and expense records MUST support
    currency, amount, date, category and note.
-   `FR-FIN-002`: Financial records MUST use exact
    decimal/minor-unit-safe representation; floating point MUST NOT be
    used for money.
-   `FR-FIN-003`: Ledger entries MUST be immutable or corrected through
    compensating entries where appropriate.
-   `FR-FIN-004`: Balances MUST be derived from ledger entries or
    reconciled snapshots.
-   `FR-FIN-005`: Multi-currency totals MUST never be combined without
    an explicit exchange-rate source and timestamp.
-   `FR-FIN-006`: CSV import MUST preview, validate and deduplicate
    before commit.
-   `FR-FIN-007`: Finance data MUST have stricter access controls and AI
    consent boundaries.
-   `FR-FIN-008`: Monthly figures MUST include only transactions inside
    the selected month in the user's timezone. Totals across
    currencies are shown per currency unless FR-FIN-005 is met.
-   `FR-FIN-009`: The mobile client MUST NOT hold money in floating
    point; it uses minor units or an exact decimal type end to end.
-   `FR-FIN-010`: Until FR-FIN-002, -005 and -008 pass their tests,
    finance figures MUST be hidden (including on Today) rather than
    shown approximately.

### 6.11 Integrations

-   `FR-INT-001`: Integrations MUST use least-privilege scopes.
-   `FR-INT-002`: Tokens MUST be encrypted at rest and revocable.
-   `FR-INT-003`: Sync jobs MUST be idempotent, retryable and
    observable.
-   `FR-INT-004`: Provider rate limits and webhook authenticity MUST be
    handled.
-   `FR-INT-005`: External event deletion and update semantics MUST be
    documented.

## 7. Non-functional requirements

-   `NFR-PERF-001`: Common local interactions SHOULD complete within 100
    ms on supported mid-range devices, excluding rendering/network
    delays.
-   `NFR-PERF-002`: Server API p95 target SHOULD be below 400 ms for
    ordinary read/write operations under agreed load.
-   `NFR-AVAIL-001`: Initial production availability objective: 99.5%
    monthly, excluding announced maintenance; revise with evidence.
-   `NFR-REL-001`: No acknowledged user write may be silently lost.
-   `NFR-SYNC-001`: Sync MUST be idempotent, resumable and safe under
    duplicate/out-of-order delivery.
-   `NFR-SYNC-002`: Every timestamp on the sync wire MUST be ISO-8601
    UTC (e.g. `2026-12-18T08:47:22.123Z`), covered by a mobile↔backend
    contract test.
-   `NFR-SYNC-003`: A change the server rejects MUST NOT disappear
    silently: it is kept until the user retries or discards it, and
    discarding restores the server's version locally.
-   `NFR-SYNC-004`: Sync MUST run on app foreground, on network
    reconnect and periodically in the background, with exponential
    backoff and at most one run at a time.
-   `NFR-SEC-001`: All network traffic MUST use TLS.
-   `NFR-SEC-002`: Secrets MUST NOT be committed to source control.
-   `NFR-SEC-003`: Authorization MUST be enforced server-side for every
    protected object.
-   `NFR-SEC-004`: The on-device database MUST be encrypted on Android
    and iOS. The key lives only in Android Keystore / iOS Keychain,
    never in logs or plain preferences. On iOS the file uses Data
    Protection and a documented backup policy.
-   `NFR-SEC-005`: No credential, even a retired one, is kept in source
    as plaintext.
-   `NFR-PRIV-001`: Data minimization, purpose limitation, retention and
    deletion MUST be implemented.
-   `NFR-I18N-001`: All user-visible strings MUST be externalized.
-   `NFR-I18N-002`: Date, time, number, currency and pluralization MUST
    be locale-aware.
-   `NFR-A11Y-001`: Web/mobile UI SHOULD meet WCAG 2.2 AA-equivalent
    accessibility goals where applicable.
-   `NFR-OBS-001`: Production MUST emit structured logs, metrics and
    traces without leaking sensitive content.
-   `NFR-TEST-001`: Critical domain rules MUST have automated unit and
    integration tests.
-   `NFR-PORT-001`: User data MUST be exportable in documented,
    machine-readable formats.
-   `NFR-OPS-001`: Backups MUST have an encrypted off-site copy, a
    scheduled restore drill and an alert when a backup is missing.
-   `NFR-OPS-002`: Deployed images MUST be pinned to explicit versions
    (third-party) or git SHAs (own images) so a release can be rolled
    back.

## 8. Global readiness

-   Use BCP 47 language tags and ICU/CLDR-compatible formatting.
-   Store timestamps in UTC; retain timezone identifiers such as
    `Europe/Berlin` for user intent.
-   Store money as integer minor units plus ISO 4217 currency code, or a
    carefully specified decimal representation.
-   Never assume a fixed week start, date format, decimal separator or
    address format.
-   Support right-to-left layout as a planned localization capability.
-   Design country-specific adapters for future financial integrations.
-   Maintain a privacy/legal review checklist for each launch country.
-   Avoid hard-coded country assumptions in domain logic.

## 9. Roles and permissions

MVP roles: - `USER`: owns and manages own data. - `SUPPORT`: access to
operational metadata only; no default access to private content. -
`ADMIN`: manages platform configuration and users' account metadata;
private content access requires a separately authorized, audited
break-glass process. - `SERVICE`: narrowly scoped machine identity.

Every request MUST be authorized by resource ownership and explicit
sharing grants. UI hiding is not authorization.

## 10. Release roadmap and acceptance criteria

### 10.1 Release roadmap

  ------------------------------------------------------------------------
  Release              Entry conditions
  -------------------- ---------------------------------------------------
  R0 Internal Alpha    P0 audit items (E17 "Phase 0") fixed: local DB
                       encryption, atomic account switch, sync timestamp
                       contract, rejected-change recovery, isolation
                       tests. Crash, sync and backend monitoring on.
                       Team tests on Android and iOS.

  R1 Public Free Beta  P0 and release-critical P1 closed. Core planner,
                       tasks, goals, habits, offline/sync stable. AI quota
                       visible. Monetization off; everyone on FREE.
                       Feedback channel and privacy-safe analytics on.

  R2 Free Stable       Finance correct or hidden. Weekly review persisted.
                       Background sync and iOS CI. Backup restore drill
                       passed. Support and privacy processes ready.

  R3 Premium Beta      User research confirms demand for Premium
                       features. Entitlement and billing tests pass.
                       Optional Premium for a small share of users; price
                       and conversion measured.

  R4 Premium Public    Store rules and billing providers checked.
                       Purchase, cancel, restore and downgrade work and
                       keep data safe. Free plan stays useful on its own.
  ------------------------------------------------------------------------

**Release gate:** no public production release until the E17 Phase 0
and Phase 1 acceptance criteria are met.

### 10.2 What to measure during the free period

Aggregate, consent-aware metrics only; never task text, goal names,
notes or transaction content.

-   Activation rate (first meaningful value reached).
-   D1 / D7 / D30 retention and weekly active users.
-   Tasks completed per active user; goal creation and progress; habit
    check-in consistency.
-   Sync success/failure rate; crash-free sessions.
-   AI requests per active user and AI cost per active user.
-   Interest in candidate Premium features.

### 10.3 Acceptance criteria for MVP release

Release candidate is acceptable only when: 1. A new user can register,
create a goal, add a milestone, create linked tasks and complete a task.
2. The same user can perform core operations offline and later sync
without silent data loss. 3. Conflicting edits follow documented rules
and are visible when user resolution is required. 4. AI can propose a
goal plan and cannot apply it without approval. 5. Users can export
their data and initiate account deletion. 6. Authorization tests prove
cross-user data access is denied. 7. Critical flows pass automated tests
on supported platforms. 8. No critical/high unresolved security finding
remains. 9. Crash, sync, API and AI-cost telemetry are available. 10.
Localization and accessibility foundations are in place. 11. Local
data is encrypted and switching accounts on one device never shows or
uploads the previous account's data. 12. No payment UI is visible during
Free Launch, and export and deletion work for every user.

## 11. Risks and mitigations

  -----------------------------------------------------------------------
  Risk                                Mitigation
  ----------------------------------- -----------------------------------
  Product becomes too broad           Protect MVP scope and measure
                                      activation

  AI plans are unrealistic            User constraints, capacity checks,
                                      preview/approval

  Sync data loss                      Outbox, idempotency, versioning,
                                      conflict tests

  Privacy breach                      Least privilege, encryption, audit,
                                      threat modelling

  High AI costs                       Model routing, caching where safe,
                                      quotas, cost budgets

  Global complexity                   Locale-aware foundations; launch
                                      markets incrementally

  Low retention                       Deliver first value quickly;
                                      measure outcomes, not notifications

  Feature parity trap                 Focus on goal-to-action loop and
                                      calm UX

  Early paywall hurts adoption        Free Launch (§4A); Premium only
                                      after demand is measured

  Lost device exposes data            Encrypted local DB, keys in OS
                                      secure storage
  -----------------------------------------------------------------------

## 12. Open decisions

These MUST be resolved by the Product Owner and documented as ADRs
before implementation:

-   Exact supported platforms and minimum OS versions.
-   Whether web is MVP or phase 2.
-   Authentication providers and account recovery method.
-   Calendar provider priority.
-   AI model/provider strategy and data processing regions.
-   Subscription provider and store billing approach --- deferred to R3.
    *Decided 2026-12-18:* launch free first (§4A).
-   Final Premium price and Free/Premium feature split --- from R1--R2
    data.
-   Production object storage: enable it, or keep uploads disabled and
    document that (AUD-016).
-   Local DB encryption library for KMP Room on Android and iOS
    (AUD-001; needs an ADR and a compatibility check).
-   Data residency and launch-country legal review.
-   Final retention policy for AI conversations and audit events.
