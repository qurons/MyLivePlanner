# AUD-008, AUD-009, AUD-010, AUD-012: finance money, Today money card, weekly review, weekly Q2 ratio

Date: 2026-12-18. Source: audit plan `MyLivePlanner-Audit-and-Free-Launch-Plan.md` (Phase 1/2).

## Verified against the code before the change

| ID | Finding | Confirmed |
|---|---|---|
| AUD-008 | Mobile money was `Double`; total balance summed every account whatever its currency; "month expense" summed every expense ever recorded; the summary endpoint used UTC month boundaries. | Yes: `FinanceFeature.kt` (`accounts.sumOf { it.balance }`, `txs.filter { EXPENSE }.sumOf`), `FinanceService.getSummary` (`ZoneOffset.UTC`). |
| AUD-009 | Today showed fixed `45 000` spent and `120 000` allowed. | Yes: `TodayUiState` defaults, never replaced. |
| AUD-010 | Weekly review lived only in UI state; "Save" only flipped a flag. | Yes: `PlannerStore.SaveReview`. Backend already had `plan_periods.review` and `PUT /plans/{type}/{date}`, but nothing synced. |
| AUD-012 | Q2 ratio counted every non-cancelled task ever, and showed a made-up 65 % before data loaded. | Yes: `PlannerStore` init, `q2RatioPercent = 65`. |

## What changed

Mobile
- `core/common`: `MinorUnits` (exact decimal text to/from minor units, half away from zero) and `MoneyFormatter.formatMinor/formatTotals`. The `Double` formatter is gone.
- `core/database` v2 with `MIGRATION_1_2`: `accounts.balanceMinor`, `transactions.amountMinor` (INTEGER, migrated as `ROUND(x*100)`), new `weekly_reviews` table (key `weekStart`), wiped with user data on account switch.
- `core/network`: `MinorUnitsSerializer`; read DTOs carry minor units; `FinanceSummaryDto` and `financeSummary()`.
- `core/sync` `SyncChangeApplier`: money read as exact minor units; `weekly_review` entity (lands on the week's row, adopts the server id, skips a row with an unsent local edit even under another id).
- Finance: totals per currency, never added across currencies; month expense filtered to the current month in the device time zone; when there is more than one currency the server's base-currency total is shown as "≈ … (central bank rate)". Transactions are pushed with the amount as decimal text.
- Today: money card shows today's real expenses (local day), the server's daily safe spend only when a month budget exists, "—" plus "No budget set" when it does not, and an empty state when there are no money records.
- Planner: weekly review loads from and saves to the database and the sync outbox; Q2 ratio counts only tasks due this ISO week, with an empty state when nothing is planned.

Backend
- `weekly_review` sync entity (`PlanningSyncHandler`, `SyncService.SYNCED_ENTITIES`), published on every WEEK plan-period save, including `PUT /plans/WEEK/{date}`. Contract added to ADR-0001.
- `FinanceService.getSummary`: day/month/year boundaries in the profile time zone (UTC fallback).

## Tests

- Mobile: `MinorUnitsTest`, `MigrationTest` (real v1 file → v2), `MoneyAndReviewApplierTest`, `FinanceMathTest`, `FinanceRemoteTest`, `FinanceParserTest`, `TodayMoneyTest`, `WeekMathTest`, `WeeklyReviewPayloadTest`.
- Backend: `WeeklyReviewAndMoneySyncApiTest` (push/pull, same-week merge, Monday rule, REST path publishes, exact decimal text, month in user time zone).

## Not done / open

- On-device conversion of mixed currencies is not done: it needs rates; the server's converted figure is shown instead, and only when online.
- Weekly review week start is fixed to Monday, although the profile has a `weekStart` preference.
