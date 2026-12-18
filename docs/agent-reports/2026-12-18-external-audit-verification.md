# External audit verification — 2026-12-18

**Input:** "MyLivePlanner — Audit Fix Plan va Free Launch Strategy" v1.0
(external code-level audit of a `MyLivePlanner-main.zip` snapshot).\
**Checked against:** `origin/main` at `117586a` (2026-12-18).\
**Method:** source reading only (grep/read). Nothing below was confirmed at
runtime; items marked *Open* still need a failing test before the fix.\
**Where it went:** TZ §4A, §10–12 (`01-PRODUCT-REQUIREMENTS-TZ.md`), SDD §8,
§10, §15 (`03-SDD.md`), backlog E17–E18 and E16 (`04-TASK-BACKLOG.md`).

Status legend: **Open** — the claim holds in current code. **Partial** —
part of the fix landed, the rest is open. **Mitigated** — risk handled
differently than the audit proposed; a smaller follow-up remains.

## P0 — release safety

| ID | Status | What the code shows today | Remaining work |
|---|---|---|---|
| AUD-001 | Open | `AndroidDatabaseBuilder.kt` and `IosDatabaseBuilder.kt` build plain Room databases; no SQLCipher or other encrypted driver in the Gradle files. | Encrypted SQLite driver; key in Android Keystore / iOS Keychain; migration of existing plain DB. |
| AUD-002 | Partial | Owner check exists (`mustWipeLocalData`, `LocalDataOwnerTest`). But in `LivePlannerRootApp.kt` the wipe runs in `runCatching {}` (error swallowed), `PREF_OWNER` is written even when the wipe failed, sync starts right after, and `wipeUserData()` is seven separate `DELETE`s, not one transaction. | One transaction; on failure keep old owner, block sync, show error. |
| AUD-003 | Open | `SyncEngine` sends `clientUpdatedAt = item.createdAt.toString()` (epoch millis as text). Backend `SyncCommand.clientUpdatedAt` is `Instant`, used for conflict checks in `PlanningSyncHandler`. Depending on the JSON mapper the value is rejected or read as seconds; either way conflict detection is wrong. | ISO-8601 UTC on the wire; contract test on both sides. |
| AUD-004 | Partial | MLP-0709 (`117586a`) shows rejections in the Today badge with a dismiss. But rejected items are deleted from the outbox, the list lives only in memory (`_lastRejected`), and the local row keeps the value the server refused. | Persist rejections; retry / discard (revert to server state). |
| AUD-005 | Open | Unit test for the owner rule exists; sync tests exist (`SyncEngineTest`, `SyncDiagnosticsTest`, backend `SyncApplyApiTest`, `SyncFeedApiTest`). No A → logout → B isolation test, no mobile↔backend contract test. | Isolation + offline/online + contract tests. |
| AUD-019 | Mitigated | `AdminBootstrap.LEAKED_DEFAULT_PASSWORD` is a detector: any admin still on the published password is re-keyed from `ADMIN_BOOTSTRAP_PASSWORD` or deactivated (covered by `AdminBootstrapTest`). The plaintext is still in source (it is already public in git history). | Replace the plaintext with its hash; confirm on the VPS that no admin matches. |

## P1 — before public release

| ID | Status | What the code shows today | Remaining work |
|---|---|---|---|
| AUD-006 | Open | `TodayFeature` `CheckHabit` upserts the habit locally and never calls `enqueueChange`; tasks do. | Enqueue habit UPSERT; model daily occurrences (SDD: unique `(habit_id, occurrence_date)`). |
| AUD-007 | Open | `synchronize()` is called only at app start (`LivePlannerRootApp`) and on manual trigger. No WorkManager, BGTaskScheduler, connectivity or lifecycle hook. No mutex against concurrent runs. | Foreground/reconnect sync, background jobs, backoff, single-flight mutex. |
| AUD-008 | Partial | Budgets are fetched for the current month from the server. But the Finance header sums `accounts.balance` across currencies and `txs` across all time, all in `Double` (`FinanceFeature.kt`). | Per-currency totals or FX with provenance; month filter for local totals; minor units. |
| AUD-009 | Open | `TodayState.todayExpense = 45_000.0` and `dailySafeSpend = 120_000.0` are defaults that are never replaced, and are shown as real figures. | Real value or `—` / empty state; hide while Finance is off. |
| AUD-010 | Open | `PlannerIntent.SaveReview` only sets `reviewSaved = true` in UI state. No entity, DAO, API or sync. | Persistent weekly review end to end. |
| AUD-011 | Open | `infra/docker-compose.yml`: `minio` and `minio-init` have `profiles: ["storage"]` only, so `--profile full` starts the backend without storage. | Add `full` to their profiles; clean-env smoke test. |

## P2 — hardening

| ID | Status | What the code shows today | Remaining work |
|---|---|---|---|
| AUD-012 | Open | `PlannerFeature` Q2 ratio counts all active tasks, not the selected week. | Bind to week range. |
| AUD-013 | Open | iOS DB at `NSHomeDirectory()/Documents/live_planner.db`; no file protection or backup exclusion. | Application Support + `NSFileProtectionComplete(UntilFirstUserAuthentication)` + backup policy. |
| AUD-014 | Open | `.github/workflows/ci.yml` runs only on `ubuntu-latest`; no iOS compile/test. | macOS job. |
| AUD-015 | Partial | Prod compose pins Prometheus, Alertmanager, Grafana; dev compose uses `minio:latest`, `mc:latest`, `prometheus:latest`; app images are tagged `:latest`. | Pin dev images; tag app images by git SHA for rollback. |
| AUD-016 | Open | Prod compose has no object storage; `MINIO_*` default to empty. | Decide: disable uploads in prod (document) or add storage. |
| AUD-017 | Open | `infra/backup/README.md` itself says the off-site copy is still to do. | Off-site encrypted copy, restore drill, alert on missing backup. |
| AUD-018 | Partial | Unit/API tests exist for sync, diagnostics, auth; no contract, isolation or finance regression suites; no coverage threshold. | See E17 tasks. |

## Free Launch / monetization claims

| Claim | Status | Evidence |
|---|---|---|
| FREE/PREMIUM plans seeded (29 000 / 249 000 UZS) | Confirmed | `V5__ai_sync_billing_admin_analytics.sql` lines 120–122. |
| `maxGoals`/`maxHabits`/`maxAccounts` limits | Seeded, **not enforced** anywhere in backend code. Good for Free Launch; must not be switched on by accident. | grep over `backend/src/main/java`. |
| AI limits hardcoded in a second place | Confirmed | `AiCoachService.enforceQuota`: decompose 3/month, week plan 1/7 days, parse 30/day, chat 10/day; `isPremium` from JWT. |
| New finding: wrong reset time | Bug | `enforceQuota` always reports `resetAt` = next local midnight and says "Bugungi … limiti" even for the monthly and 7-day windows. Folded into MLP-FREE-002. |
| Payment UX in mobile | None found | No premium / paywall / subscription code in `mobile/`. Admin has an internal billing page only. MLP-FREE-003 is therefore mostly a guard (keep it off), not a removal. |
| Billing backend | Exists | `billing` module: `/api/v1/billing/plans`, Google Play verify + webhook. Stays dark until R3. |
