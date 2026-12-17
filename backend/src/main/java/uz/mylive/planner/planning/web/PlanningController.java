package uz.mylive.planner.planning.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import uz.mylive.planner.planning.api.PlanningApi;
import uz.mylive.planner.planning.application.PlanningService;
import uz.mylive.planner.planning.domain.*;
import uz.mylive.planner.shared.security.CurrentUser;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class PlanningController {

    private final PlanningService planningService;

    public PlanningController(PlanningService planningService) {
        this.planningService = planningService;
    }

    @GetMapping("/visions")
    public List<Vision> getVisions(@AuthenticationPrincipal Jwt jwt) {
        return planningService.listVisions(CurrentUser.id(jwt));
    }

    public record VisionRequest(UUID areaId, @NotBlank String statement, int horizonYear, String workviewText, String lifeviewText) {}

    @PostMapping("/visions")
    @ResponseStatus(HttpStatus.CREATED)
    public Vision createVision(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody VisionRequest req) {
        return planningService.createVision(
                CurrentUser.id(jwt), req.areaId(), req.statement(), req.horizonYear(), req.workviewText(), req.lifeviewText());
    }

    @GetMapping("/goals")
    public List<Goal> getGoals(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) Goal.Level level,
            @RequestParam(required = false) Goal.Status status,
            @RequestParam(required = false) UUID areaId
    ) {
        return planningService.listGoals(CurrentUser.id(jwt), level, status, areaId);
    }

    @PostMapping("/goals")
    @ResponseStatus(HttpStatus.CREATED)
    public Goal createGoal(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PlanningApi.DraftGoalCommand req) {
        return planningService.createGoalEntity(CurrentUser.id(jwt), req);
    }

    @GetMapping("/goals/{id}/tree")
    public PlanningService.GoalTreeNode getGoalTree(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return planningService.getGoalTree(CurrentUser.id(jwt), id);
    }

    public record CheckinRequest(@NotNull BigDecimal value, String note) {}

    @PostMapping("/goals/{id}/checkins")
    @ResponseStatus(HttpStatus.CREATED)
    public GoalCheckin checkinGoal(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody CheckinRequest req
    ) {
        return planningService.checkinGoal(CurrentUser.id(jwt), id, req.value(), req.note());
    }

    @DeleteMapping("/goals/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteGoal(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        planningService.deleteGoal(CurrentUser.id(jwt), id);
    }

    @GetMapping("/goals/{id}/milestones")
    public List<Milestone> getMilestones(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return planningService.listMilestones(CurrentUser.id(jwt), id);
    }

    public record MilestoneRequest(@NotBlank String title, LocalDate dueDate) {}

    @PostMapping("/goals/{id}/milestones")
    @ResponseStatus(HttpStatus.CREATED)
    public Milestone createMilestone(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody MilestoneRequest req
    ) {
        return planningService.createMilestone(CurrentUser.id(jwt), id, req.title(), req.dueDate());
    }

    @PostMapping("/milestones/{id}/complete")
    public Milestone completeMilestone(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return planningService.completeMilestone(CurrentUser.id(jwt), id);
    }

    @GetMapping("/plans/{periodType}/{date}")
    public PlanPeriod getPlanPeriod(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable PlanPeriod.PeriodType periodType,
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return planningService.getOrCreatePlanPeriod(CurrentUser.id(jwt), periodType, date);
    }

    public record PlanPeriodRequest(List<String> priorities, Map<String, Object> review) {}

    @PutMapping("/plans/{periodType}/{date}")
    public PlanPeriod putPlanPeriod(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable PlanPeriod.PeriodType periodType,
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestBody PlanPeriodRequest req
    ) {
        return planningService.upsertPlanPeriod(CurrentUser.id(jwt), periodType, date, req.priorities(), req.review());
    }

    @GetMapping("/tasks")
    public List<Task> getTasks(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID goalId
    ) {
        return planningService.listTasks(CurrentUser.id(jwt), from, to, goalId);
    }

    @PostMapping("/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    public Task createTask(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PlanningService.TaskInput req) {
        return planningService.createTaskEntity(CurrentUser.id(jwt), req);
    }

    @PatchMapping("/tasks/{id}")
    public Task patchTask(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @RequestBody PlanningService.TaskPatch patch
    ) {
        return planningService.updateTask(CurrentUser.id(jwt), id, patch);
    }

    public record CompleteTaskRequest(Short energyImpact, Short engagement) {}

    @PostMapping("/tasks/{id}/complete")
    public Task completeTask(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @RequestBody(required = false) CompleteTaskRequest req
    ) {
        return planningService.completeTask(
                CurrentUser.id(jwt), id,
                req != null ? req.energyImpact() : null,
                req != null ? req.engagement() : null);
    }

    @DeleteMapping("/tasks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTask(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        planningService.deleteTask(CurrentUser.id(jwt), id);
    }

    @GetMapping("/habits")
    public List<Habit> getHabits(@AuthenticationPrincipal Jwt jwt) {
        return planningService.listHabitEntities(CurrentUser.id(jwt));
    }

    @PostMapping("/habits")
    @ResponseStatus(HttpStatus.CREATED)
    public Habit createHabit(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PlanningService.HabitInput req) {
        return planningService.createHabitEntity(CurrentUser.id(jwt), req);
    }

    public record HabitLogRequest(LocalDate date, Integer count, HabitLog.Status status, String note) {}

    @PostMapping("/habits/{id}/logs")
    public Habit logHabit(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @RequestBody HabitLogRequest req
    ) {
        return planningService.logHabit(CurrentUser.id(jwt), id, req.date(), req.count() != null ? req.count() : 1, req.status(), req.note());
    }

    @GetMapping("/habits/audit")
    public List<HabitAuditItem> getHabitAudit(@AuthenticationPrincipal Jwt jwt) {
        return planningService.listHabitAudit(CurrentUser.id(jwt));
    }

    public record HabitAuditRequest(@NotBlank String name, String rating) {}

    @PostMapping("/habits/audit")
    @ResponseStatus(HttpStatus.CREATED)
    public HabitAuditItem addHabitAudit(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody HabitAuditRequest req) {
        return planningService.createHabitAuditItem(CurrentUser.id(jwt), req.name(), req.rating());
    }

    @GetMapping("/odyssey-plans")
    public List<OdysseyPlan> getOdysseyPlans(@AuthenticationPrincipal Jwt jwt) {
        return planningService.listOdysseyPlans(CurrentUser.id(jwt));
    }

    public record OdysseyRequest(
            short variant, @NotBlank String title, List<Map<String, Object>> timeline,
            List<String> questions, short resources, short likeability, short confidence, short coherence
    ) {}

    @PostMapping("/odyssey-plans")
    @ResponseStatus(HttpStatus.CREATED)
    public OdysseyPlan createOdyssey(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody OdysseyRequest req) {
        return planningService.saveOdysseyPlan(CurrentUser.id(jwt), req.variant(), req.title(),
                req.timeline(), req.questions(), req.resources(), req.likeability(), req.confidence(), req.coherence());
    }

    @PostMapping("/odyssey-plans/{id}/choose")
    public OdysseyPlan chooseOdyssey(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return planningService.chooseOdysseyPlan(CurrentUser.id(jwt), id);
    }

    @GetMapping("/experiments")
    public List<Experiment> getExperiments(@AuthenticationPrincipal Jwt jwt) {
        return planningService.listExperiments(CurrentUser.id(jwt));
    }

    public record ExperimentRequest(UUID odysseyPlanId, @NotBlank String question, String method, String whoWhere) {}

    @PostMapping("/experiments")
    @ResponseStatus(HttpStatus.CREATED)
    public Experiment createExperiment(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ExperimentRequest req) {
        return planningService.createExperiment(CurrentUser.id(jwt), req.odysseyPlanId(), req.question(), req.method(), req.whoWhere());
    }

    @GetMapping("/decisions")
    public List<Decision> getDecisions(@AuthenticationPrincipal Jwt jwt) {
        return planningService.listDecisions(CurrentUser.id(jwt));
    }

    public record DecisionRequest(
            @NotBlank String title, List<Map<String, Object>> options,
            List<Map<String, Object>> criteria, String chosenOption, String reason, LocalDate reviewAt
    ) {}

    @PostMapping("/decisions")
    @ResponseStatus(HttpStatus.CREATED)
    public Decision createDecision(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DecisionRequest req) {
        return planningService.createDecision(CurrentUser.id(jwt), req.title(), req.options(), req.criteria(),
                req.chosenOption(), req.reason(), req.reviewAt());
    }
}
