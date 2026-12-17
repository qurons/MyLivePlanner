# 04 --- Task Backlog

## 1. Prioritization

-   **P0:** release blocker / foundation.
-   **P1:** MVP critical.
-   **P2:** post-MVP high value.
-   **P3:** later / optional.

Effort is a relative estimate (S/M/L/XL), not a time commitment. The
Orchestrator must re-estimate after repository inspection.

## 2. Epics

  Epic   Name                                           Priority
  ------ ---------------------------------------------- ----------
  E00    Repository discovery and baseline              P0
  E01    Architecture and engineering foundation        P0
  E02    Identity, profile and preferences              P0
  E03    Goals and milestones                           P1
  E04    Projects and tasks                             P1
  E05    Today and weekly planner                       P1
  E06    Habits and routines                            P1
  E07    Offline sync and conflict handling             P0
  E08    AI proposal workflow                           P1
  E09    Insights and weekly review                     P2
  E10    Security, privacy and compliance foundations   P0
  E11    Localization and accessibility                 P1
  E12    Observability and release engineering          P0
  E13    Finance                                        P2
  E14    Calendar integrations                          P2
  E15    Shared goals and family                        P3
  E16    Billing and subscriptions                      P2

## 3. Backlog

### E00 --- Repository discovery

-   `MLP-0001` \[P0, M\] Inventory repository modules, build tools,
    dependency versions and runtime requirements.
-   `MLP-0002` \[P0, M\] Run existing build, tests, lint and static
    analysis; record baseline failures.
-   `MLP-0003` \[P0, M\] Map current code to target requirements and
    identify gaps.
-   `MLP-0004` \[P0, S\] Identify exposed secrets, default credentials
    and risky configuration.
-   `MLP-0005` \[P0, M\] Produce ADR proposal and implementation
    sequence.

### E01 --- Engineering foundation

-   `MLP-0101` \[P0, M\] Define module boundaries and dependency rules.
-   `MLP-0102` \[P0, M\] Standardize API error envelope and validation.
-   `MLP-0103` \[P0, M\] Add OpenAPI generation/validation to CI.
-   `MLP-0104` \[P0, M\] Add structured logs, correlation IDs and
    health/readiness endpoints.
-   `MLP-0105` \[P0, M\] Establish migration and rollback policy.
-   `MLP-0106` \[P0, M\] Add CI checks for formatting, tests, security
    and build artifacts.

### E02 --- Identity and profile

-   `MLP-0201` \[P0, M\] Implement/verify registration and
    authentication.
-   `MLP-0202` \[P0, M\] Implement refresh rotation and session
    revocation.
-   `MLP-0203` \[P1, S\] Implement profile, locale, timezone, week-start
    and currency preferences.
-   `MLP-0204` \[P1, M\] Add account recovery and anti-enumeration
    behavior.
-   `MLP-0205` \[P1, M\] Implement data export and deletion request
    lifecycle.

### E03 --- Goals and milestones

-   `MLP-0301` \[P1, M\] Implement life areas.
-   `MLP-0302` \[P1, L\] Implement goal aggregate and lifecycle.
-   `MLP-0303` \[P1, M\] Implement goal hierarchy validation and cycle
    prevention.
-   `MLP-0304` \[P1, M\] Implement milestones and measurable success
    criteria.
-   `MLP-0305` \[P1, M\] Implement progress calculation strategies.
-   `MLP-0306` \[P1, M\] Add goal history and audit events.

### E04 --- Projects and tasks

-   `MLP-0401` \[P1, M\] Implement quick task capture.
-   `MLP-0402` \[P1, L\] Implement task lifecycle, priority, estimate
    and due date.
-   `MLP-0403` \[P1, M\] Implement project lifecycle and goal linkage.
-   `MLP-0404` \[P1, M\] Implement task ordering and stable pagination.
-   `MLP-0405` \[P1, M\] Implement recurring task model with
    deterministic instances.
-   `MLP-0406` \[P1, M\] Add task completion history and idempotent
    command handling.

### E05 --- Planner

-   `MLP-0501` \[P1, M\] Implement Today query and view model.
-   `MLP-0502` \[P1, M\] Implement weekly planning view and date
    navigation.
-   `MLP-0503` \[P1, L\] Implement time blocks distinct from due dates.
-   `MLP-0504` \[P1, M\] Implement availability and capacity
    calculation.
-   `MLP-0505` \[P1, M\] Add over-capacity warnings and rescheduling UX.
-   `MLP-0506` \[P1, M\] Preserve task history during replanning.

### E06 --- Habits

-   `MLP-0601` \[P1, M\] Implement habit definition and cadence.
-   `MLP-0602` \[P1, M\] Implement occurrence state model.
-   `MLP-0603` \[P1, M\] Implement timezone-safe occurrence generation.
-   `MLP-0604` \[P1, M\] Implement consistency metrics and transparent
    calculations.

### E07 --- Offline sync

-   `MLP-0701` \[P0, L\] Specify sync operation envelope and cursor
    protocol.
-   `MLP-0702` \[P0, L\] Implement transactional local outbox.
-   `MLP-0703` \[P0, L\] Implement server idempotency and deduplication.
-   `MLP-0704` \[P0, L\] Implement server outbox/change feed.
-   `MLP-0705` \[P0, L\] Implement client pull/apply/ack flow.
-   `MLP-0706` \[P0, L\] Implement entity-specific conflict policy.
-   `MLP-0707` \[P0, M\] Implement tombstones and retention.
-   `MLP-0708` \[P0, L\] Add multi-device, duplicate, out-of-order and
    offline tests.
-   `MLP-0709` \[P0, M\] Add sync diagnostics and user-visible recovery
    states.

### E08 --- AI

-   `MLP-0801` \[P1, M\] Define AI provider interface and model routing
    configuration.
-   `MLP-0802` \[P1, M\] Implement consent-aware context builder.
-   `MLP-0803` \[P1, M\] Define typed goal-plan proposal schema.
-   `MLP-0804` \[P1, M\] Implement proposal validation and persistence.
-   `MLP-0805` \[P1, M\] Implement approval, edit, reject and undo flow.
-   `MLP-0806` \[P1, M\] Add per-user usage/cost ledger and quotas.
-   `MLP-0807` \[P1, M\] Add prompt-injection and authorization tests.
-   `MLP-0808` \[P2, M\] Build AI evaluation dataset and regression
    runner.

### E09 --- Insights and review

-   `MLP-0901` \[P2, M\] Define metric semantics and denominators.
-   `MLP-0902` \[P2, M\] Implement goal/task/habit progress views.
-   `MLP-0903` \[P2, M\] Implement weekly review flow.
-   `MLP-0904` \[P2, M\] Add AI-assisted review summary with source
    attribution.

### E10 --- Security and privacy

-   `MLP-1001` \[P0, M\] Remove default credentials and enforce secure
    provisioning.
-   `MLP-1002` \[P0, M\] Complete object-level authorization matrix and
    tests.
-   `MLP-1003` \[P0, L\] Validate local database encryption on each
    supported platform.
-   `MLP-1004` \[P0, M\] Add secrets scanning and dependency/container
    scanning.
-   `MLP-1005` \[P0, M\] Add privacy data inventory and retention
    schedule.
-   `MLP-1006` \[P0, M\] Implement privileged admin audit and
    break-glass controls.
-   `MLP-1007` \[P1, M\] Implement consent and AI data-category
    controls.
-   `MLP-1008` \[P1, M\] Verify export and deletion across
    backups/derived data policy.

### E11 --- Localization and accessibility

-   `MLP-1101` \[P1, M\] Externalize all UI strings.
-   `MLP-1102` \[P1, M\] Implement locale-aware date/number/currency
    formatting.
-   `MLP-1103` \[P1, M\] Test timezone and daylight-saving transitions.
-   `MLP-1104` \[P1, M\] Add screen reader labels and dynamic text
    support.
-   `MLP-1105` \[P2, L\] Add RTL layout support and Arabic localization.

### E12 --- Observability and release

-   `MLP-1201` \[P0, M\] Add API latency/error dashboards.
-   `MLP-1202` \[P0, M\] Add sync and background job dashboards.
-   `MLP-1203` \[P0, M\] Add crash/error reporting with privacy-safe
    redaction.
-   `MLP-1204` \[P0, M\] Define backup RPO/RTO and perform restore
    drill.
-   `MLP-1205` \[P0, M\] Create staging/production deployment workflow.
-   `MLP-1206` \[P0, M\] Add release checklist and rollback procedure.

### E13 --- Finance (post-MVP)

-   `MLP-1301` \[P2, L\] Design append-only ledger and correction
    semantics.
-   `MLP-1302` \[P2, M\] Implement manual income/expense entry.
-   `MLP-1303` \[P2, M\] Implement budgets and savings goals.
-   `MLP-1304` \[P2, M\] Implement multi-currency reporting with
    explicit FX provenance.
-   `MLP-1305` \[P2, M\] Implement CSV import preview, validation and
    deduplication.

### E14 --- Calendar integrations (post-MVP)

-   `MLP-1401` \[P2, M\] Define provider abstraction and OAuth scope
    matrix.
-   `MLP-1402` \[P2, L\] Integrate first selected calendar provider.
-   `MLP-1403` \[P2, L\] Implement two-way sync conflict policy.
-   `MLP-1404` \[P2, M\] Add webhook/polling reliability and provider
    rate-limit handling.

### E15 --- Shared goals (later)

-   `MLP-1501` \[P3, L\] Define workspace and sharing permission model.
-   `MLP-1502` \[P3, M\] Implement invitation and revocation.
-   `MLP-1503` \[P3, L\] Implement shared goal progress with per-field
    visibility.

### E16 --- Billing (post-MVP)

-   `MLP-1601` \[P2, M\] Define free/premium entitlements.
-   `MLP-1602` \[P2, L\] Implement subscription provider abstraction.
-   `MLP-1603` \[P2, M\] Verify webhooks, retries and entitlement
    reconciliation.
-   `MLP-1604` \[P2, M\] Implement transparent upgrade, cancellation and
    restore purchase flows.

## 4. Dependency notes

-   E00 precedes all implementation.
-   E01, E02, E07 and E10 are foundational.
-   E03 and E04 precede meaningful E05 and E08.
-   E08 requires E10 consent and authorization foundations.
-   E09 requires stable domain events and metric definitions.
-   E13--E16 are not MVP blockers unless product validation changes
    scope.

## 5. Definition of Ready

A task is Ready only when: - User/problem and expected outcome are
clear. - Scope and non-goals are written. - Acceptance criteria are
testable. - Dependencies and affected modules are identified. - API/data
contract changes are described. - Security/privacy impact is
considered. - UX states (loading, empty, error, offline) are considered
where relevant.

## 6. Definition of Done

A task is Done only when: - Code follows module ownership and repository
conventions. - Automated tests cover normal, edge and failure paths. -
Authorization and validation are enforced server-side. - Migrations are
safe and documented. - Observability and error handling are present. -
Accessibility/localization are considered. - Documentation and API
contracts are updated. - CI passes. - No unrelated files or dependencies
are changed. - Orchestrator accepts the evidence and records any
follow-up debt.

## 7. Release gates

-   **Gate A --- Baseline:** repository inventory and builds are
    reproducible.
-   **Gate B --- Architecture:** ADRs accepted; module boundaries clear.
-   **Gate C --- Vertical slice:** signup → goal → task → complete works
    end-to-end.
-   **Gate D --- Offline reliability:** multi-device sync tests pass.
-   **Gate E --- Security:** no unresolved critical/high findings.
-   **Gate F --- Beta:** telemetry, support, export and deletion work.
-   **Gate G --- Public launch:** release checklist, rollback and
    operational ownership complete.
