# 02 --- MyLivePlanner Product Planner

## 1. Planning philosophy

MyLivePlanner uses a hierarchy that connects direction to execution
without forcing every user to plan ten years ahead.

**Life Area → Vision (optional) → Goal → Milestone → Project → Task →
Time Block → Review**

Habits may support one or more goals but are not required to belong to a
goal. Notes and reflections can link to any entity.

### Entity definitions

-   **Life Area:** broad domain such as Learning, Work, Relationships,
    Health, Creativity or Finance. User-defined; examples are not
    prescriptions.
-   **Vision:** optional long-term direction, not a measurable
    commitment.
-   **Goal:** desired outcome with a measurable or explicitly
    qualitative success definition.
-   **Milestone:** checkpoint that indicates meaningful progress toward
    a goal.
-   **Project:** bounded set of work that produces an outcome.
-   **Task:** actionable unit with a clear next step.
-   **Time Block:** planned time allocation; distinct from a deadline.
-   **Habit:** repeatable behavior with a cadence and tracking rule.
-   **Review:** reflection on progress, constraints, and next
    adjustments.

## 2. Planning horizons

  Horizon            Purpose                        Required?
  ------------------ ------------------------------ -------------
  Long-term vision   Direction and values           No
  Annual             Major outcomes                 No
  Quarterly          Focus and milestones           Recommended
  Monthly            Progress and capacity check    Optional
  Weekly             Select realistic commitments   Core
  Daily              Choose next actions            Core

Do not require a user to fill every horizon. A user can start with a
single task or goal.

## 3. Goal specification template

Each goal should define: - Title. - Why it matters (optional,
private). - Desired outcome. - Success measure and unit (optional). -
Baseline and target (if measurable). - Start and target dates
(optional). - Life area. - Priority or importance. - Constraints and
dependencies. - Linked milestones/projects/tasks. - Status: `draft`,
`active`, `paused`, `completed`, `cancelled`, `archived`. - Progress
method: `milestone_weighted`, `manual`, `metric_based`, `task_derived`
(only where valid).

### Goal quality prompts

The system may ask: - What would be observably different when this is
achieved? - How will you know you made progress? - What is the smallest
useful next step? - What constraints should the plan respect?

These prompts are optional and must not block creation.

## 4. Weekly planning workflow

1.  Review last week's completed work and open commitments.
2.  Choose up to a manageable number of weekly outcomes; do not enforce
    a universal limit.
3.  Select tasks linked to those outcomes.
4.  Estimate available capacity from user-defined working/personal time.
5.  Flag overcommitment when estimated work exceeds available capacity.
6.  Add time blocks manually or accept AI suggestions.
7.  Keep unscheduled tasks visible.
8.  Confirm the plan.

### Capacity model

`available_capacity = user_defined_available_minutes - blocked_minutes - buffer_minutes`

`planned_load = sum(estimated_minutes for scheduled tasks)`

If `planned_load > available_capacity`, show a warning and offer
options: - Reduce scope. - Move a task. - Shorten or split a task. -
Leave it unscheduled. - Change availability.

Never silently move deadlines or mark work complete.

## 5. Daily planning workflow

Today view sections: 1. Date and contextual greeting (optional; no
forced motivational copy). 2. Top priorities selected by user. 3.
Scheduled time blocks. 4. Due and overdue tasks. 5. Quick capture. 6.
Habits due today. 7. Optional daily reflection.

User can: - Reorder tasks. - Reschedule a time block. - Mark complete. -
Defer with a reason (optional). - Convert an item into a project/task. -
Ask AI for a suggested adjustment.

### Daily planning rules

-   Due date is not the same as scheduled start/end.
-   Completed work remains completed after replanning.
-   A deferred task retains its history and original due-date audit.
-   Timezone changes must not unexpectedly shift date-only tasks.
-   Avoid guilt-inducing overdue labels; use neutral language.

## 6. Habit planning

Habit schedule types: - Daily. - Selected weekdays. - N times per
week. - Custom interval. - Flexible target per period.

Occurrence states: - `completed` - `skipped` - `missed` - `paused` -
`not_due`

A missing record is not automatically equivalent to failure. Analytics
must define how each state contributes.

Avoid treating streak length as the only measure. Provide: - Completion
rate over selected period. - Consistency trend. - User-defined target
adherence. - Optional longest streak. - Pause periods excluded
transparently.

## 7. AI planning contract

AI receives a structured context package, not unrestricted database
access.

### Context package

-   User locale/timezone and planning preferences.
-   Relevant active goals and success criteria.
-   Linked milestones/projects/tasks.
-   Availability and existing time blocks.
-   User-selected constraints.
-   Explicitly consented habit or finance summaries.

### AI output schema (conceptual)

``` json
{
  "summary": "Short explanation",
  "assumptions": ["Assumption requiring user confirmation"],
  "proposed_goals": [],
  "proposed_milestones": [],
  "proposed_tasks": [],
  "proposed_time_blocks": [],
  "risks": [],
  "questions": [],
  "confidence": "low|medium|high"
}
```

AI output must be validated against domain rules. The model does not
write directly to the database. The application converts an approved
proposal into a command handled by domain services.

### AI planning rules

-   Do not invent user availability.
-   Do not assume a goal deadline if none was provided.
-   Do not schedule beyond available capacity without explicit
    confirmation.
-   Do not infer sensitive traits from behavior.
-   Do not treat an estimate as a fact.
-   Clearly label generated content.
-   Let users edit every proposed item before applying.
-   Preserve the original plan and record accepted changes.

## 8. Weekly review template

1.  What moved forward?
2.  Which outcomes were completed?
3.  What was postponed and why?
4.  What created friction?
5.  What should continue, stop or change?
6.  What are next week's top outcomes?
7.  Is the planned workload realistic?

AI may summarize objective app data and user-written answers only with
appropriate consent. It must distinguish data from interpretation.

## 9. Information architecture and key screens

### MVP screens

-   Welcome / sign-in.
-   Progressive onboarding.
-   Today.
-   Quick capture.
-   Goal list and goal detail.
-   Goal editor.
-   Milestone list/editor.
-   Project and task list/detail.
-   Week planner.
-   Habit list/detail.
-   AI proposal review.
-   Basic insights.
-   Settings/privacy/export.

### UX constraints

-   A user should be able to capture a task in one short interaction.
-   Primary navigation should remain stable.
-   Avoid showing every module on the home screen.
-   Empty states must explain the next useful action.
-   Support keyboard, screen reader, text scaling and sufficient
    contrast.
-   Use consistent loading, empty, offline, error and retry states.

## 10. Product metrics

Activation: - Account created. - First goal created. - First task
created. - First plan confirmed. - First task completed.

Engagement: - Weekly active planners. - Weekly review completion. -
Goal-linked task ratio. - Plan-to-execution rate. - Reschedule rate and
reasons (where voluntarily provided).

Outcome: - Milestones completed. - Goals progressing. - User-reported
usefulness. - Percentage of AI proposals accepted, edited or rejected.

Guardrails: - Notification opt-out. - App crashes. - Sync failures. -
Data export/deletion failures. - AI cost per active user. - Support
contacts and privacy complaints.

Never optimize for screen time or notification opens as the primary
measure of user success.
