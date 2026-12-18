package uz.mylive.planner.planning.application;

import org.springframework.stereotype.Component;
import uz.mylive.planner.planning.domain.Goal;
import uz.mylive.planner.planning.domain.Habit;
import uz.mylive.planner.planning.domain.PlanPeriod;
import uz.mylive.planner.planning.domain.Task;
import uz.mylive.planner.planning.infrastructure.GoalRepository;
import uz.mylive.planner.planning.infrastructure.HabitRepository;
import uz.mylive.planner.planning.infrastructure.PlanPeriodRepository;
import uz.mylive.planner.planning.infrastructure.TaskRepository;
import uz.mylive.planner.shared.domain.BaseEntity;
import uz.mylive.planner.shared.sync.*;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

/**
 * Applies pushed goal, task, habit and weekly review changes (ADR-0001). Every write goes through
 * {@link PlanningService}'s save helpers, which publish the canonical state to the change feed.
 */
@Component
class PlanningSyncHandler implements SyncEntityHandler {

    private final PlanningService planning;
    private final GoalRepository goalRepo;
    private final TaskRepository taskRepo;
    private final HabitRepository habitRepo;
    private final PlanPeriodRepository periodRepo;

    PlanningSyncHandler(PlanningService planning, GoalRepository goalRepo, TaskRepository taskRepo, HabitRepository habitRepo,
                        PlanPeriodRepository periodRepo) {
        this.planning = planning;
        this.goalRepo = goalRepo;
        this.taskRepo = taskRepo;
        this.habitRepo = habitRepo;
        this.periodRepo = periodRepo;
    }

    @Override
    public Set<String> entities() {
        return Set.of("goal", "task", "habit", PlanningService.WEEKLY_REVIEW);
    }

    @Override
    public SyncApplyResult apply(SyncCommand cmd) {
        return switch (cmd.entity()) {
            case "goal" -> applyGoal(cmd);
            case "task" -> applyTask(cmd);
            case "habit" -> applyHabit(cmd);
            case PlanningService.WEEKLY_REVIEW -> applyWeeklyReview(cmd);
            default -> throw new IllegalArgumentException(cmd.entity());
        };
    }

    @Override
    public void republish(UUID userId, String entity, UUID entityId) {
        switch (entity) {
            case "goal" -> goalRepo.findById(entityId).filter(g -> userId.equals(g.getUserId())).ifPresent(planning::saveGoal);
            case "task" -> taskRepo.findById(entityId).filter(t -> userId.equals(t.getUserId())).ifPresent(planning::saveTask);
            case "habit" -> habitRepo.findById(entityId).filter(h -> userId.equals(h.getUserId())).ifPresent(planning::saveHabit);
            case PlanningService.WEEKLY_REVIEW -> periodRepo.findById(entityId)
                    .filter(p -> userId.equals(p.getUserId()) && p.getPeriodType() == PlanPeriod.PeriodType.WEEK)
                    .ifPresent(planning::savePlanPeriod);
            default -> { }
        }
    }

    // --- goal ---

    private SyncApplyResult applyGoal(SyncCommand cmd) {
        UUID userId = cmd.userId();
        SyncData d = cmd.data();
        Optional<Goal> existing = owned(goalRepo.findById(cmd.entityId()), userId, Goal::getUserId);
        if (cmd.isDelete()) {
            existing.filter(g -> !g.isDeleted()).ifPresent(g -> planning.deleteGoal(userId, g.getId()));
            return existing.isPresent() ? SyncApplyResult.applied() : SyncApplyResult.noop();
        }
        if (existing.isPresent() && existing.get().isDeleted()) return SyncApplyResult.deleteWins();

        boolean creating = existing.isEmpty();
        Goal g = existing.orElseGet(() -> {
            Goal n = new Goal();
            n.setId(cmd.entityId());
            n.setUserId(userId);
            return n;
        });
        Map<String, Object> overwritten = new LinkedHashMap<>();
        UUID oldParent = g.getParentId();

        if (creating || d.has("title")) {
            String title = d.requiredText("title", 255);
            track(overwritten, "title", g.getTitle(), title, g, cmd, creating);
            g.setTitle(title);
        }
        if (d.has("why")) {
            String why = d.text("why", 5000);
            track(overwritten, "why", g.getWhy(), why, g, cmd, creating);
            g.setWhy(why);
        }
        if (d.has("level")) g.setLevel(require(d.enumValue("level", Goal.Level.class), "level"));
        if (d.has("parentId")) {
            UUID parentId = d.uuid("parentId");
            if (parentId != null) {
                if (parentId.equals(g.getId())) throw SyncRejectedException.invalidField("parentId");
                goalRepo.findByIdAndUserIdAndDeletedAtIsNull(parentId, userId)
                        .orElseThrow(() -> SyncRejectedException.missingReference("parentId"));
            }
            g.setParentId(parentId);
        }
        if (d.has("metricType")) g.setMetricType(require(d.enumValue("metricType", Goal.MetricType.class), "metricType"));
        if (d.has("startValue")) g.setStartValue(require(d.decimal("startValue"), "startValue"));
        if (d.has("targetValue")) g.setTargetValue(require(d.decimal("targetValue"), "targetValue"));
        if (d.has("dueDate")) g.setDueDate(d.date("dueDate"));
        if (d.has("status")) g.setStatus(require(d.enumValue("status", Goal.Status.class), "status"));
        if (creating) g.setCurrentValue(g.getStartValue());
        g.setProgress(g.computeMetricProgress());
        // "progress" is server-computed and ignored.

        Goal saved = planning.saveGoal(g);

        // Measured progress is never blindly overwritten: a changed value becomes a check-in (history kept).
        BigDecimal current = d.has("currentValue") ? d.decimal("currentValue") : null;
        if (current != null && current.compareTo(saved.getCurrentValue()) != 0) {
            planning.checkinGoal(userId, saved.getId(), current, "sync");
        }
        planning.recalculateGoalUpwards(userId, saved.getParentId());
        if (!Objects.equals(oldParent, saved.getParentId())) planning.recalculateGoalUpwards(userId, oldParent);
        return SyncApplyResult.applied(overwritten);
    }

    // --- task ---

    private SyncApplyResult applyTask(SyncCommand cmd) {
        UUID userId = cmd.userId();
        SyncData d = cmd.data();
        Optional<Task> existing = owned(taskRepo.findById(cmd.entityId()), userId, Task::getUserId);
        if (cmd.isDelete()) {
            existing.filter(t -> !t.isDeleted()).ifPresent(t -> planning.deleteTask(userId, t.getId()));
            return existing.isPresent() ? SyncApplyResult.applied() : SyncApplyResult.noop();
        }
        if (existing.isPresent() && existing.get().isDeleted()) return SyncApplyResult.deleteWins();

        boolean creating = existing.isEmpty();
        Task t = existing.orElseGet(() -> {
            Task n = new Task();
            n.setId(cmd.entityId());
            n.setUserId(userId);
            return n;
        });
        Map<String, Object> overwritten = new LinkedHashMap<>();
        UUID oldGoal = t.getGoalId();
        Task.Status oldStatus = creating ? Task.Status.TODO : t.getStatus();

        if (creating || d.has("title")) {
            String title = d.requiredText("title", 255);
            track(overwritten, "title", t.getTitle(), title, t, cmd, creating);
            t.setTitle(title);
        }
        if (d.has("notes")) {
            String notes = d.text("notes", 10_000);
            track(overwritten, "notes", t.getNotes(), notes, t, cmd, creating);
            t.setNotes(notes);
        }
        if (d.has("goalId")) {
            UUID goalId = d.uuid("goalId");
            if (goalId != null) {
                goalRepo.findByIdAndUserIdAndDeletedAtIsNull(goalId, userId)
                        .orElseThrow(() -> SyncRejectedException.missingReference("goalId"));
            }
            t.setGoalId(goalId);
        }
        if (d.has("dueDate")) t.setDueDate(d.date("dueDate"));
        if (d.has("startTime")) t.setStartTime(d.time("startTime"));
        if (d.has("durationMin")) {
            Integer duration = d.integer("durationMin");
            if (duration != null && (duration < 0 || duration > 24 * 60)) throw SyncRejectedException.invalidField("durationMin");
            t.setDurationMin(duration);
        }
        if (d.has("quadrant")) t.setQuadrant(require(d.enumValue("quadrant", Task.Quadrant.class), "quadrant"));
        if (d.has("isBigRock")) t.setBigRock(require(d.bool("isBigRock"), "isBigRock"));
        if (d.has("isMit")) t.setMit(require(d.bool("isMit"), "isMit"));

        // Completion is an idempotent state transition: completedAt is set once, cleared on reopen.
        Task.Status newStatus = d.has("status") ? require(d.enumValue("status", Task.Status.class), "status") : oldStatus;
        t.setStatus(newStatus);
        if (newStatus == Task.Status.DONE && t.getCompletedAt() == null) t.setCompletedAt(Instant.now());
        if (newStatus != Task.Status.DONE) t.setCompletedAt(null);

        Task saved = planning.saveTask(t);
        if (newStatus == Task.Status.DONE && oldStatus != Task.Status.DONE) {
            planning.publishTaskCompleted(saved);
        }
        planning.recalculateGoalUpwards(userId, saved.getGoalId());
        if (!Objects.equals(oldGoal, saved.getGoalId())) planning.recalculateGoalUpwards(userId, oldGoal);
        return SyncApplyResult.applied(overwritten);
    }

    // --- habit ---

    private SyncApplyResult applyHabit(SyncCommand cmd) {
        UUID userId = cmd.userId();
        SyncData d = cmd.data();
        Optional<Habit> existing = owned(habitRepo.findById(cmd.entityId()), userId, Habit::getUserId);
        if (cmd.isDelete()) {
            existing.filter(h -> !h.isDeleted()).ifPresent(h -> {
                h.softDelete();
                planning.saveHabit(h);
            });
            return existing.isPresent() ? SyncApplyResult.applied() : SyncApplyResult.noop();
        }
        if (existing.isPresent() && existing.get().isDeleted()) return SyncApplyResult.deleteWins();

        boolean creating = existing.isEmpty();
        Habit h = existing.orElseGet(() -> {
            Habit n = new Habit();
            n.setId(cmd.entityId());
            n.setUserId(userId);
            return n;
        });
        Map<String, Object> overwritten = new LinkedHashMap<>();

        if (creating || d.has("title")) {
            String title = d.requiredText("title", 255);
            track(overwritten, "title", h.getTitle(), title, h, cmd, creating);
            h.setTitle(title);
        }
        if (d.has("identityStatement")) h.setIdentityStatement(d.text("identityStatement", 255));
        if (d.has("minimalVersion")) h.setMinimalVersion(d.text("minimalVersion", 255));
        if (d.has("cueTime")) h.setCueTime(d.time("cueTime"));
        if (d.has("cuePlace")) h.setCuePlace(d.text("cuePlace", 128));
        if (d.has("goalId")) {
            UUID goalId = d.uuid("goalId");
            if (goalId != null) {
                goalRepo.findByIdAndUserIdAndDeletedAtIsNull(goalId, userId)
                        .orElseThrow(() -> SyncRejectedException.missingReference("goalId"));
            }
            h.setGoalId(goalId);
        }
        // Streaks are server-computed from habit logs and ignored here.
        planning.saveHabit(h);
        if (d.has("checkinDate")) {
            LocalDate date = require(d.date("checkinDate"), "checkinDate");
            Boolean done = d.bool("checkinDone");
            planning.checkinHabit(userId, h.getId(), date, done == null || done);
        }
        return SyncApplyResult.applied(overwritten);
    }

    // --- weekly review (a WEEK plan period's review) ---

    /**
     * One review per user and ISO week. Two devices can create the same week under different ids:
     * the change then goes onto the week's existing row, and the published state (with that row's
     * id and the week) tells both devices which row is canonical.
     */
    private SyncApplyResult applyWeeklyReview(SyncCommand cmd) {
        UUID userId = cmd.userId();
        SyncData d = cmd.data();
        Optional<PlanPeriod> byId = owned(periodRepo.findById(cmd.entityId()), userId, PlanPeriod::getUserId);
        if (byId.isPresent() && byId.get().getPeriodType() != PlanPeriod.PeriodType.WEEK) {
            throw SyncRejectedException.invalidField("id");
        }
        if (cmd.isDelete()) {
            byId.filter(p -> !p.isDeleted()).ifPresent(p -> {
                p.softDelete();
                planning.savePlanPeriod(p);
            });
            return byId.isPresent() ? SyncApplyResult.applied() : SyncApplyResult.noop();
        }

        LocalDate weekStart = byId.map(PlanPeriod::getPeriodStart).orElse(null);
        if (d.has("weekStart") || weekStart == null) {
            LocalDate sent = require(d.date("weekStart"), "weekStart");
            if (sent.getDayOfWeek() != DayOfWeek.MONDAY) throw SyncRejectedException.invalidField("weekStart");
            if (weekStart != null && !weekStart.equals(sent)) throw SyncRejectedException.invalidField("weekStart");
            weekStart = sent;
        }
        LocalDate week = weekStart;
        Optional<PlanPeriod> existing = byId.isPresent() ? byId
                : periodRepo.findByUserIdAndPeriodTypeAndPeriodStart(userId, PlanPeriod.PeriodType.WEEK, week);
        if (existing.isPresent() && existing.get().isDeleted()) return SyncApplyResult.deleteWins();

        boolean creating = existing.isEmpty();
        PlanPeriod p = existing.orElseGet(() -> {
            PlanPeriod n = new PlanPeriod();
            n.setId(cmd.entityId());
            n.setUserId(userId);
            n.setPeriodType(PlanPeriod.PeriodType.WEEK);
            n.setPeriodStart(week);
            return n;
        });
        Map<String, Object> review = new LinkedHashMap<>(p.getReview() != null ? p.getReview() : Map.of());
        Map<String, Object> overwritten = new LinkedHashMap<>();
        if (d.has("lesson")) {
            String lesson = Objects.requireNonNullElse(d.text("lesson", 5000), "");
            track(overwritten, "lesson", review.get("lesson"), lesson, p, cmd, creating);
            review.put("lesson", lesson);
        }
        if (d.has("influenceStep")) {
            String step = Objects.requireNonNullElse(d.text("influenceStep", 1000), "");
            track(overwritten, "influenceStep", review.get("influenceStep"), step, p, cmd, creating);
            review.put("influenceStep", step);
        }
        for (String flag : PlanningService.WEEKLY_REVIEW_FLAG_FIELDS) {
            if (d.has(flag)) review.put(flag, require(d.bool(flag), flag));
        }
        p.setReview(review);
        planning.savePlanPeriod(p);
        return SyncApplyResult.applied(overwritten);
    }

    // --- helpers ---

    private static <E> Optional<E> owned(Optional<E> found, UUID userId, java.util.function.Function<E, UUID> owner) {
        if (found.isPresent() && !userId.equals(owner.apply(found.get()))) throw SyncRejectedException.notOwned();
        return found;
    }

    private static <T> T require(T value, String field) {
        if (value == null) throw SyncRejectedException.invalidField(field);
        return value;
    }

    /**
     * Records the server value a push replaces when the server copy changed after the device made
     * its edit, so a concurrent edit is kept in the conflict log instead of vanishing.
     */
    private static void track(Map<String, Object> overwritten, String field, Object oldValue, Object newValue,
                              BaseEntity entity, SyncCommand cmd, boolean creating) {
        if (creating || oldValue == null || Objects.equals(oldValue, newValue)) return;
        Instant serverUpdated = entity.getUpdatedAt();
        if (cmd.clientUpdatedAt() != null && serverUpdated != null && serverUpdated.isAfter(cmd.clientUpdatedAt())) {
            overwritten.put(field, oldValue);
        }
    }
}
