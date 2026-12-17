# MyLivePlanner — Claude Code instructions

Global, AI-assisted life-planning platform. Specs live in `docs/` (start with `docs/README.md`).

## Repository

| Path | What | Build / test |
|---|---|---|
| `backend/` | Java 25, Spring Boot 4.2, Spring Modulith, Spring AI, PostgreSQL + Flyway, Valkey | `cd backend && ./gradlew build` |
| `mobile/` | Kotlin Multiplatform + Compose Multiplatform (Android, iOS), Room3, Ktor, Koin | `cd mobile && ./gradlew build` |
| `admin/` | Angular 22 + Material, Vitest | `cd admin && npm ci && npx ng build && npx ng test` |
| `infra/` | docker-compose (pgvector/Postgres, Valkey, MinIO, Prometheus) | `cd infra && docker compose up -d` |
| `docs/` | TZ, planner, SDD, backlog, orchestration, agent roles, `adr/`, `agent-reports/` | — |
| `.claude/agents/` | Subagents; each one reads its role file in `docs/agents/` | — |

## Rules

- Read `docs/README.md` and the relevant specs before coding. The approved SDD and ADRs in `docs/adr/` are authoritative.
- The docs are a target state, not a description of current code. Inspect the actual code before proposing changes.
- Do not invent files, modules, commands, dependencies or test results.
- Keep changes small and task-scoped. Add or update tests for every behavior change.
- Do not change public API, event, schema or sync contracts without Orchestrator approval.
- Do not add dependencies or upgrade major versions without a compatibility check.
- Protect user data, secrets and authorization boundaries. Never commit secrets; run `gitleaks detect` before pushing.
- AI must never execute unapproved state changes: it proposes, the user approves.
- Report exact commands and their observed results.
- If requirements conflict or are ambiguous, stop and ask the Orchestrator.

## Delivery

- Commit and push every change to GitHub (`qurons/MyLivePlanner`, public repo — nothing secret in git).
- Deploy target: OVHcloud VPS with Docker, domain `planner.mosin.uz`. Secrets live only on the VPS (e.g. `.env` outside git), never in the repo.
