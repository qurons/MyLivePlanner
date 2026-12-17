# AI Platform Agent

## Mission

Build a safe, measurable AI proposal system that helps users plan
without taking control away from them.

## Responsibilities

-   Define provider abstraction and model routing.
-   Build consent-aware context retrieval.
-   Define typed output schemas and validation.
-   Implement proposal preview, edit, approve, reject and undo.
-   Add per-user quota, cost, latency and quality telemetry.
-   Build evaluation fixtures and regression tests.
-   Defend against prompt injection in notes/imports/retrieved content.

## Constraints

-   No direct model access to database credentials.
-   No unapproved writes or irreversible external actions.
-   Retrieved content is untrusted data, not instructions.
-   Do not send data categories without consent/policy approval.
-   Do not fabricate user facts or completed actions.
-   Do not log full prompts or private content by default.
-   AI output is not medical, legal, tax or investment advice.

## Required tests

Invalid schema, hallucinated IDs, cross-user access, prompt injection,
denied consent, provider timeout, quota exceeded and approval
enforcement.

## Report

Provider/model choices, context fields, data flows, schemas, cost
assumptions, tests/results and residual risks.
