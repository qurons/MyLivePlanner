# MyLivePlanner --- Engineering Documentation Pack

**Purpose:** Build MyLivePlanner as a global, AI-assisted life-planning
platform using Claude Code, specialized agents, and one orchestrator.

## Document map

  -----------------------------------------------------------------------
  File                                Purpose
  ----------------------------------- -----------------------------------
  `01-PRODUCT-REQUIREMENTS-TZ.md`     Product vision, scope, Free
                                      Launch and freemium strategy
                                      (§4A), requirements, release
                                      roadmap R0--R4, acceptance
                                      criteria

  `02-PLANNER.md`                     Product planning model, domain
                                      hierarchy, UX flows, planning rules

  `03-SDD.md`                         Software Design Description:
                                      architecture, modules, data, APIs,
                                      sync, AI, security

  `04-TASK-BACKLOG.md`                Epics, prioritized tasks,
                                      dependencies, Definition of
                                      Ready/Done, audit remediation
                                      (E17), Free Launch (E18), agent
                                      work packets

  `05-CLAUDE-CODE-ORCHESTRATION.md`   Multi-agent operating model,
                                      orchestration rules, handoffs and
                                      gates

  `agent-reports/2026-12-18-external-  Code check of the external audit
  audit-verification.md`              (AUD-001..019, Free Launch)

  `agents/00-ORCHESTRATOR.md`         Lead agent instructions

  `agents/01-PRODUCT-ARCHITECT.md`    Product and requirements agent

  `agents/02-BACKEND-AGENT.md`        Backend implementation agent

  `agents/03-MOBILE-AGENT.md`         Kotlin Multiplatform agent

  `agents/04-WEB-ADMIN-AGENT.md`      Web/admin agent

  `agents/05-DATA-AGENT.md`           Database and synchronization agent

  `agents/06-AI-AGENT.md`             AI platform agent

  `agents/07-DEVOPS-AGENT.md`         Infrastructure and delivery agent

  `agents/08-QA-AGENT.md`             Test and quality agent

  `agents/09-SECURITY-AGENT.md`       Security and privacy agent

  `agents/10-UX-AGENT.md`             UX and accessibility agent
  -----------------------------------------------------------------------

## How to use

1.  Place this documentation pack in the repository, preferably under
    `/docs`.
2.  Ask the Orchestrator to inspect the actual repository before
    implementation.
3.  Have agents produce a repository-specific gap report. Do not assume
    this specification matches existing code.
4.  Approve architecture decisions and the MVP scope before parallel
    implementation.
5.  Implement vertical slices behind feature flags where appropriate.
6.  Require tests, documentation, and acceptance evidence before
    merging.

## Normative language

-   **MUST**: mandatory requirement.
-   **SHOULD**: recommended unless a documented reason exists.
-   **MAY**: optional.
-   Requirements are identified as `FR-*`, `NFR-*`, `SEC-*`, `SYNC-*`,
    and `AI-*`.

## Important implementation principle

This pack is a target-state specification, not proof that the current
repository already implements these capabilities. All technology
versions, dependencies, build commands, and existing modules MUST be
verified against the repository and official compatibility documentation
before changing them.
