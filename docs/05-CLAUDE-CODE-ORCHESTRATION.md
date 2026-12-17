# 05 --- Claude Code Multi-Agent Orchestration

## 1. Objective

Use Claude Code with one Orchestrator and specialized agents. The
Orchestrator owns sequencing, shared context, task assignment,
integration, quality gates and final acceptance. Specialized agents own
bounded deliverables and must not independently redefine product scope
or architecture.

## 2. Agent topology

``` mermaid
flowchart TD
  PO[Product Owner / Human] --> O[Orchestrator]
  O --> PA[Product Architect]
  O --> UX[UX Agent]
  O --> BE[Backend Agent]
  O --> MOB[Mobile Agent]
  O --> WEB[Web/Admin Agent]
  O --> DATA[Data & Sync Agent]
  O --> AI[AI Agent]
  O --> SEC[Security Agent]
  O --> DEV[DevOps Agent]
  O --> QA[QA Agent]
  PA --> O
  UX --> O
  BE --> O
  MOB --> O
  WEB --> O
  DATA --> O
  AI --> O
  SEC --> O
  DEV --> O
  QA --> O
```

## 3. Orchestrator responsibilities

The Orchestrator MUST: - Inspect repository before delegating
implementation. - Maintain source-of-truth decisions in `/docs`. - Break
work into bounded tasks with acceptance criteria. - Assign one owner per
task and list collaborators. - Avoid concurrent edits to the same files
unless explicitly coordinated. - Define interfaces/contracts before
parallel implementation. - Require agents to report changed files,
tests, risks and open questions. - Review diffs and run integration
checks. - Reject unsupported assumptions and unverified claims. - Keep a
decision log and update backlog status. - Ask the human for decisions
that affect product scope, privacy, cost or irreversible behavior. -
Never claim tests passed unless actually run and observed.

The Orchestrator MUST NOT: - Delegate vague tasks such as "build the
whole backend". - Allow agents to independently add dependencies or
alter architecture. - Merge code without tests and review. - allow
agents to change public API contracts without coordination. - expose
secrets in prompts, logs or artifacts. - run destructive commands
without explicit approval.

## 4. Standard task packet

Every agent assignment must contain: 1. Task ID and title. 2. User
outcome. 3. Scope and explicit non-goals. 4. Relevant requirements and
ADRs. 5. Files/modules allowed to change. 6. Interfaces/contracts. 7.
Dependencies. 8. Acceptance criteria. 9. Required tests. 10. Expected
report format.

## 5. Agent response contract

Every agent returns: - **Status:** complete / blocked / partial. -
**Summary:** what changed and why. - **Files changed:** exact paths. -
**Contracts changed:** APIs, events, schemas, migrations. - **Tests
run:** exact commands and observed result. - **Risks:** security, data,
performance, compatibility. - **Open questions:** decisions required. -
**Follow-up tasks:** backlog IDs. - **Evidence:** test output references
or concise excerpts.

Do not report "done" when code is merely drafted or tests were not run.

## 6. Parallelization rules

Safe to parallelize after contracts are frozen: - UX flow specification
and backend domain design. - Backend module implementation and mobile
screen scaffolding against approved API contracts. - DevOps pipeline and
isolated module work. - QA test design while implementation proceeds.

Do not parallelize: - Multiple agents editing the same
schema/migration. - API producer and consumer before contract
agreement. - Sync protocol implementation before conflict semantics are
accepted. - AI tools and domain commands before permission/approval
model is agreed. - Broad refactors across modules without one owner.

## 7. Workflow

### Stage 0 --- Discover

Orchestrator inventories repository, reads current docs, runs baseline
build/tests, maps current implementation and reports unknowns.

### Stage 1 --- Decide

Product Architect proposes scope and ADRs. Security reviews data
boundaries. Human approves material decisions.

### Stage 2 --- Contract

Define domain objects, API schemas, event contracts, sync protocol and
UI state contracts.

### Stage 3 --- Implement vertical slices

Prefer end-to-end increments: 1. Identity/profile. 2. Goal creation. 3.
Task linked to goal. 4. Today/weekly planner. 5. Offline sync. 6. AI
proposal and approval. 7. Insights/review.

### Stage 4 --- Integrate

Orchestrator integrates branches/changes, resolves conflicts, runs full
test suite and checks architecture boundaries.

### Stage 5 --- Release gate

QA and Security agents provide independent reports. Human approves
release.

## 8. Branch and commit policy

Suggested: - `main` protected. - Short-lived feature branches:
`feat/MLP-0302-goal-aggregate`. - One logical task per branch/PR where
practical. - Conventional commits where repository convention allows. -
No force-push to shared branches. - Migrations reviewed separately. -
Generated files and lockfiles changed only when necessary.

## 9. Shared files and coordination

Source of truth: - `/docs/01-PRODUCT-REQUIREMENTS-TZ.md` -
`/docs/02-PLANNER.md` - `/docs/03-SDD.md` - `/docs/04-TASK-BACKLOG.md` -
`/docs/adr/` - `/docs/agent-reports/`

Before editing a shared file, an agent must tell the Orchestrator. Only
the designated owner edits a given shared artifact in a task cycle.

## 10. Claude Code project setup

Recommended repository structure:

``` text
.claude/
  agents/
    orchestrator.md
    product-architect.md
    backend.md
    mobile.md
    web-admin.md
    data-sync.md
    ai.md
    devops.md
    qa.md
    security.md
    ux.md
  settings.json              # only reviewed, least-privilege settings
CLAUDE.md
docs/
  01-PRODUCT-REQUIREMENTS-TZ.md
  02-PLANNER.md
  03-SDD.md
  04-TASK-BACKLOG.md
  05-CLAUDE-CODE-ORCHESTRATION.md
  adr/
  agent-reports/
```

Use Claude Code's supported subagent configuration format for the
installed version. The files in `agents/` in this pack are role
instructions; adapt their frontmatter/model/tool permissions to the
exact Claude Code version rather than assuming undocumented fields.

## 11. Root CLAUDE.md starter instructions

-   Read `/docs/README.md` and all relevant specifications before
    coding.
-   Treat the approved SDD and ADRs as authoritative.
-   Inspect actual code before proposing changes.
-   Do not invent files, modules, commands, dependencies or test
    results.
-   Keep changes small and task-scoped.
-   Do not change contracts without Orchestrator approval.
-   Add/update tests for every behavior change.
-   Protect user data, secrets and authorization boundaries.
-   Never allow AI to execute unapproved state changes.
-   Report exact commands and results.
-   If requirements conflict or are ambiguous, stop and ask the
    Orchestrator.
