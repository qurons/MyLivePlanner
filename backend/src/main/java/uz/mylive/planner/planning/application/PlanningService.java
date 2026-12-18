package uz.mylive.planner.planning.application;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.mylive.planner.planning.api.PlanningApi;
import uz.mylive.planner.planning.api.TaskCompletedEvent;
import uz.mylive.planner.planning.domain.*;
import uz.mylive.planner.planning.infrastructure.*;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.sync.SyncableChange;
import uz.mylive.planner.shared.error.ErrorCode;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

@Service
public class PlanningService implements PlanningApi {

    private final VisionRepository visionRepo;
    private final GoalRepository goalRepo;
    private final GoalCheckinRepository checkinRepo;
    private final MilestoneRepository milestoneRepo;
    private final PlanPeriodRepository periodRepo;
    private final TaskRepository taskRepo;
    private final HabitRepository habitRepo;
    private final HabitLogRepository habitLogRepo;
    private final OdysseyPlanRepository odysseyRepo;
    private final ExperimentRepository experimentRepo;
    private final DecisionRepository decisionRepo;
    private final HabitAuditItemRepository auditRepo;
    private final ApplicationEventPublisher events;
    private final uz.mylive.planner.profile.api.ProfileApi profileApi;

    public PlanningService(
            VisionRepository visionRepo,
            GoalRepository goalRepo,
            GoalCheckinRepository checkinRepo,
            MilestoneRepository milestoneRepo,
            PlanPeriodRepository periodRepo,
            TaskRepository taskRepo,
            HabitRepository habitRepo,
            HabitLogRepository habitLogRepo,
            OdysseyPlanRepository odysseyRepo,
            ExperimentRepository experimentRepo,
            DecisionRepository decisionRepo,
            HabitAuditItemRepository auditRepo,
            ApplicationEventPublisher events,
            uz.mylive.planner.profile.api.ProfileApi profileApi
    ) {
        this.profileApi = profileApi;
        this.visionRepo = visionRepo;
        this.goalRepo = goalRepo;
        this.checkinRepo = checkinRepo;
        this.milestoneRepo = milestoneRepo;
        this.periodRepo = periodRepo;
        this.taskRepo = taskRepo;
        this.habitRepo = habitRepo;
        this.habitLogRepo = habitLogRepo;
        this.odysseyRepo = odysseyRepo;
        this.experimentRepo = experimentRepo;
        this.decisionRepo = decisionRepo;
        this.auditRepo = auditRepo;
        this.events = events;
    }

    public List<Vision> listVisions(UUID userId) {
        return visionRepo.findAllByUserIdAndDeletedAtIsNullOrderByHorizonYearAsc(userId);
    }

    @Transactional
    public Vision createVision(UUID userId, UUID areaId, String statement, int horizonYear, String workview, String lifeview) {
        requireOwnedArea(userId, areaId);
        Vision v = new Vision();
        v.setUserId(userId);
        v.setAreaId(areaId);
        v.setStatement(statement);
        v.setHorizonYear(horizonYear);
        v.setWorkviewText(workview);
        v.setLifeviewText(lifeview);
        return visionRepo.save(v);
    }

    public List<Goal> listGoals(UUID userId, Goal.Level level, Goal.Status status, UUID areaId) {
        return goalRepo.search(userId, level, status, areaId);
    }

    public record GoalTreeNode(Goal goal, List<GoalTreeNode> children, List<Task> tasks) {}

    public GoalTreeNode getGoalTree(UUID userId, UUID rootGoalId) {
        Goal root = requireGoal(userId, rootGoalId);
        List<Goal> allGoals = goalRepo.findAllByUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(userId);
        // Two queries for the whole tree: the user's goals, then the tasks of every goal in it.
        java.util.Map<UUID, List<Goal>> childrenByParent = new java.util.HashMap<>();
        for (Goal g : allGoals) {
            if (g.getParentId() != null) childrenByParent.computeIfAbsent(g.getParentId(), k -> new java.util.ArrayList<>()).add(g);
        }
        java.util.Set<UUID> subtree = new java.util.LinkedHashSet<>();
        java.util.ArrayDeque<Goal> queue = new java.util.ArrayDeque<>(List.of(root));
        while (!queue.isEmpty()) {
            Goal g = queue.poll();
            if (subtree.add(g.getId())) queue.addAll(childrenByParent.getOrDefault(g.getId(), List.of()));
        }
        java.util.Map<UUID, List<Task>> tasksByGoal = new java.util.HashMap<>();
        for (Task t : taskRepo.findAllByUserIdAndGoalIdInAndDeletedAtIsNull(userId, subtree)) {
            tasksByGoal.computeIfAbsent(t.getGoalId(), k -> new java.util.ArrayList<>()).add(t);
        }
        return buildNode(root, childrenByParent, tasksByGoal, new java.util.HashSet<>());
    }

    private GoalTreeNode buildNode(Goal current, java.util.Map<UUID, List<Goal>> childrenByParent,
                                   java.util.Map<UUID, List<Task>> tasksByGoal, java.util.Set<UUID> seen) {
        seen.add(current.getId());
        List<GoalTreeNode> childNodes = childrenByParent.getOrDefault(current.getId(), List.of()).stream()
                .filter(child -> !seen.contains(child.getId())) // a parent cycle cannot recurse forever
                .map(child -> buildNode(child, childrenByParent, tasksByGoal, seen))
                .toList();
        return new GoalTreeNode(current, childNodes, tasksByGoal.getOrDefault(current.getId(), List.of()));
    }

    @Transactional
    public Goal createGoalEntity(UUID userId, DraftGoalCommand cmd) {
        requireOwnedGoal(userId, cmd.parentId(), "parentId");
        Goal g = new Goal();
        g.setUserId(userId);
        g.setParentId(cmd.parentId());
        g.setLevel(cmd.level() != null ? Goal.Level.valueOf(cmd.level().toUpperCase()) : Goal.Level.YEARLY);
        g.setTitle(cmd.title());
        g.setWhy(cmd.why());
        g.setMetricType(cmd.metricType() != null ? Goal.MetricType.valueOf(cmd.metricType().toUpperCase()) : Goal.MetricType.PERCENT);
        g.setStartValue(cmd.startValue() != null ? cmd.startValue() : BigDecimal.ZERO);
        g.setTargetValue(cmd.targetValue() != null ? cmd.targetValue() : new BigDecimal("100"));
        g.setCurrentValue(g.getStartValue());
        g.setUnit(cmd.unit());
        g.setDueDate(cmd.dueDate());
        g.setSource(cmd.source() != null ? cmd.source() : "USER");
        g.setProgress(g.computeMetricProgress());
        Goal saved = saveGoal(g);
        recalculateGoalUpwards(userId, saved.getParentId());
        return saved;
    }

    @Transactional
    public GoalCheckin checkinGoal(UUID userId, UUID goalId, BigDecimal value, String note) {
        Goal goal = requireGoal(userId, goalId);
        GoalCheckin checkin = new GoalCheckin();
        checkin.setUserId(userId);
        checkin.setGoalId(goalId);
        checkin.setValue(value);
        checkin.setNote(note);
        checkin.setCheckedAt(Instant.now());
        GoalCheckin saved = checkinRepo.save(checkin);

        goal.setCurrentValue(value);
        goal.setProgress(goal.computeMetricProgress());
        if (goal.getProgress().compareTo(new BigDecimal("100.00")) >= 0) {
            goal.setStatus(Goal.Status.COMPLETED);
        }
        saveGoal(goal);
        recalculateGoalUpwards(userId, goal.getParentId());
        return saved;
    }

    @Transactional
    public void deleteGoal(UUID userId, UUID goalId) {
        Goal goal = requireGoal(userId, goalId);
        goal.softDelete();
        saveGoal(goal);
        recalculateGoalUpwards(userId, goal.getParentId());
    }

    public List<Milestone> listMilestones(UUID userId, UUID goalId) {
        requireGoal(userId, goalId);
        return milestoneRepo.findAllByGoalIdAndDeletedAtIsNullOrderBySortOrderAsc(goalId);
    }

    @Transactional
    public Milestone createMilestone(UUID userId, UUID goalId, String title, LocalDate dueDate) {
        requireGoal(userId, goalId);
        Milestone m = new Milestone();
        m.setUserId(userId);
        m.setGoalId(goalId);
        m.setTitle(title);
        m.setDueDate(dueDate);
        return milestoneRepo.save(m);
    }

    @Transactional
    public Milestone completeMilestone(UUID userId, UUID milestoneId) {
        Milestone m = milestoneRepo.findById(milestoneId)
                .filter(item -> item.getUserId().equals(userId) && item.getDeletedAt() == null)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Milestone topilmadi"));
        m.setDoneAt(Instant.now());
        return milestoneRepo.save(m);
    }

    public PlanPeriod getOrCreatePlanPeriod(UUID userId, PlanPeriod.PeriodType type, LocalDate start) {
        return periodRepo.findByUserIdAndPeriodTypeAndPeriodStartAndDeletedAtIsNull(userId, type, start)
                .orElseGet(() -> {
                    PlanPeriod p = new PlanPeriod();
                    p.setUserId(userId);
                    p.setPeriodType(type);
                    p.setPeriodStart(start);
                    return p;
                });
    }

    @Transactional
    public PlanPeriod upsertPlanPeriod(UUID userId, PlanPeriod.PeriodType type, LocalDate start,
                                       List<String> priorities, Map<String, Object> review) {
        PlanPeriod p = getOrCreatePlanPeriod(userId, type, start);
        if (priorities != null) p.setPriorities(new ArrayList<>(priorities));
        if (review != null) p.setReview(new LinkedHashMap<>(review));
        return savePlanPeriod(p);
    }

    public List<Task> listTasks(UUID userId, LocalDate from, LocalDate to, UUID goalId) {
        List<Task> tasks = (from != null && to != null)
                ? taskRepo.findAllByUserIdAndDueDateBetweenAndDeletedAtIsNullOrderByDueDateAscStartTimeAsc(userId, from, to)
                : taskRepo.findAllByUserIdAndDeletedAtIsNullOrderByDueDateAscSortOrderAsc(userId);
        if (goalId != null) {
            return tasks.stream().filter(t -> goalId.equals(t.getGoalId())).toList();
        }
        return tasks;
    }

    @Transactional
    public Task createTaskEntity(UUID userId, TaskInput input) {
        requireOwnedGoal(userId, input.goalId(), "goalId");
        requireOwnedRole(userId, input.roleId());
        Task t = new Task();
        t.setUserId(userId);
        t.setGoalId(input.goalId());
        t.setRoleId(input.roleId());
        t.setTitle(input.title());
        t.setNotes(input.notes());
        t.setDueDate(input.dueDate());
        t.setStartTime(input.startTime());
        t.setDurationMin(input.durationMin());
        t.setPriority(input.priority() != null ? input.priority() : 2);
        t.setQuadrant(input.quadrant() != null ? Task.Quadrant.valueOf(input.quadrant().toUpperCase()) : Task.Quadrant.Q2);
        t.setBigRock(Boolean.TRUE.equals(input.bigRock()));
        t.setMit(Boolean.TRUE.equals(input.mit()));
        t.setRrule(input.rrule());
        Task saved = saveTask(t);
        recalculateGoalUpwards(userId, saved.getGoalId());
        return saved;
    }

    @Transactional
    public Task updateTask(UUID userId, UUID taskId, TaskPatch patch) {
        Task t = taskRepo.findByIdAndUserIdAndDeletedAtIsNull(taskId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Vazifa topilmadi"));
        if (patch.title() != null) t.setTitle(patch.title());
        if (patch.notes() != null) t.setNotes(patch.notes());
        if (patch.dueDate() != null) t.setDueDate(patch.dueDate());
        if (patch.startTime() != null) t.setStartTime(patch.startTime());
        if (patch.durationMin() != null) t.setDurationMin(patch.durationMin());
        if (patch.quadrant() != null) t.setQuadrant(Task.Quadrant.valueOf(patch.quadrant().toUpperCase()));
        if (patch.bigRock() != null) t.setBigRock(patch.bigRock());
        if (patch.mit() != null) t.setMit(patch.mit());
        return saveTask(t);
    }

    @Transactional
    public Task completeTask(UUID userId, UUID taskId, Short energyImpact, Short engagement) {
        Task t = taskRepo.findByIdAndUserIdAndDeletedAtIsNull(taskId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Vazifa topilmadi"));
        t.setStatus(Task.Status.DONE);
        t.setCompletedAt(Instant.now());
        if (energyImpact != null) t.setEnergyImpact(energyImpact);
        if (engagement != null) t.setEngagement(engagement);
        Task saved = saveTask(t);
        recalculateGoalUpwards(userId, saved.getGoalId());
        events.publishEvent(new TaskCompletedEvent(userId, saved.getId(), saved.getGoalId()));
        return saved;
    }

    @Transactional
    public void deleteTask(UUID userId, UUID taskId) {
        Task t = taskRepo.findByIdAndUserIdAndDeletedAtIsNull(taskId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Vazifa topilmadi"));
        t.softDelete();
        saveTask(t);
        recalculateGoalUpwards(userId, t.getGoalId());
    }

    public List<Habit> listHabitEntities(UUID userId) {
        return habitRepo.findAllByUserIdAndDeletedAtIsNullAndArchivedFalseOrderByCreatedAtAsc(userId);
    }

    @Transactional
    public Habit createHabitEntity(UUID userId, HabitInput input) {
        requireOwnedGoal(userId, input.goalId(), "goalId");
        requireOwnedRole(userId, input.roleId());
        if (input.stackAfterHabitId() != null
                && habitRepo.findByIdAndUserIdAndDeletedAtIsNull(input.stackAfterHabitId(), userId).isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "stackAfterHabitId: odat topilmadi");
        }
        Habit h = new Habit();
        h.setUserId(userId);
        h.setGoalId(input.goalId());
        h.setRoleId(input.roleId());
        h.setTitle(input.title());
        h.setKind(input.kind() != null ? Habit.Kind.valueOf(input.kind().toUpperCase()) : Habit.Kind.BUILD);
        h.setIdentityStatement(input.identityStatement());
        h.setCueTime(input.cueTime());
        h.setCuePlace(input.cuePlace());
        h.setStackAfterHabitId(input.stackAfterHabitId());
        h.setMinimalVersion(input.minimalVersion());
        h.setBundleWith(input.bundleWith());
        h.setReward(input.reward());
        h.setTargetCount(input.targetCount() != null ? input.targetCount() : 1);
        h.setUnit(input.unit());
        return saveHabit(h);
    }

    @Transactional
    public Habit logHabit(UUID userId, UUID habitId, LocalDate date, int count, HabitLog.Status status, String note) {
        Habit habit = habitRepo.findByIdAndUserIdAndDeletedAtIsNull(habitId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Odat topilmadi"));
        LocalDate targetDate = date != null ? date : LocalDate.now();
        HabitLog log = habitLogOf(userId, habitId, targetDate);
        log.setCount(count);
        log.setStatus(status != null ? status : HabitLog.Status.DONE);
        log.setNote(note);
        habitLogRepo.save(log);
        return recomputeStreaks(habit);
    }

    /**
     * A device check-in from sync (AUD-006): marks [date] done, or takes the mark back. One log per
     * habit and day, so the same check-in from two devices lands on the same row.
     */
    @Transactional
    public Habit checkinHabit(UUID userId, UUID habitId, LocalDate date, boolean done) {
        Habit habit = habitRepo.findByIdAndUserIdAndDeletedAtIsNull(habitId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Odat topilmadi"));
        if (done) {
            HabitLog log = habitLogOf(userId, habitId, date);
            log.setStatus(HabitLog.Status.DONE);
            if (log.getCount() < 1) log.setCount(1);
            habitLogRepo.save(log);
        } else {
            habitLogRepo.findByHabitIdAndLogDate(habitId, date)
                    .filter(l -> !l.isDeleted())
                    .ifPresent(l -> {
                        l.softDelete();
                        habitLogRepo.save(l);
                    });
        }
        return recomputeStreaks(habit);
    }

    /** The day's log, brought back if it was taken back earlier ((habit_id, log_date) is unique). */
    private HabitLog habitLogOf(UUID userId, UUID habitId, LocalDate date) {
        HabitLog log = habitLogRepo.findByHabitIdAndLogDate(habitId, date).orElseGet(() -> {
            HabitLog nl = new HabitLog();
            nl.setUserId(userId);
            nl.setHabitId(habitId);
            nl.setLogDate(date);
            return nl;
        });
        log.setDeletedAt(null);
        return log;
    }

    private Habit recomputeStreaks(Habit habit) {
        List<HabitLog> logsDesc = habitLogRepo.findAllByHabitIdAndDeletedAtIsNullOrderByLogDateDesc(habit.getId());
        int current = PlanningCalculator.computeCurrentStreak(logsDesc);
        habit.setStreakCurrent(current);
        if (current > habit.getStreakBest()) {
            habit.setStreakBest(current);
        }
        return saveHabit(habit);
    }

    public List<OdysseyPlan> listOdysseyPlans(UUID userId) {
        return odysseyRepo.findAllByUserIdAndDeletedAtIsNullOrderByVariantAsc(userId);
    }

    @Transactional
    public OdysseyPlan saveOdysseyPlan(UUID userId, short variant, String title,
                                       List<Map<String, Object>> timeline, List<String> questions,
                                       short resources, short likeability, short confidence, short coherence) {
        OdysseyPlan plan = new OdysseyPlan();
        plan.setUserId(userId);
        plan.setVariant(variant);
        plan.setTitle(title);
        if (timeline != null) plan.setTimeline(timeline);
        if (questions != null) plan.setQuestions(questions);
        plan.setResources(resources);
        plan.setLikeability(likeability);
        plan.setConfidence(confidence);
        plan.setCoherence(coherence);
        return odysseyRepo.save(plan);
    }

    @Transactional
    public OdysseyPlan chooseOdysseyPlan(UUID userId, UUID planId) {
        List<OdysseyPlan> plans = odysseyRepo.findAllByUserIdAndDeletedAtIsNullOrderByVariantAsc(userId);
        OdysseyPlan target = null;
        for (OdysseyPlan p : plans) {
            boolean match = p.getId().equals(planId);
            p.setChosen(match);
            if (match) target = p;
        }
        if (target == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Odisseya rejasi topilmadi");
        }
        odysseyRepo.saveAll(plans);
        return target;
    }

    public List<Experiment> listExperiments(UUID userId) {
        return experimentRepo.findAllByUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(userId);
    }

    @Transactional
    public Experiment createExperiment(UUID userId, UUID odysseyPlanId, String question, String method, String whoWhere) {
        Experiment exp = new Experiment();
        exp.setUserId(userId);
        exp.setOdysseyPlanId(odysseyPlanId);
        exp.setQuestion(question);
        exp.setMethod(method != null ? method.toUpperCase() : "CONVERSATION");
        exp.setWhoWhere(whoWhere);
        return experimentRepo.save(exp);
    }

    public List<Decision> listDecisions(UUID userId) {
        return decisionRepo.findAllByUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(userId);
    }

    @Transactional
    public Decision createDecision(UUID userId, String title, List<Map<String, Object>> options,
                                   List<Map<String, Object>> criteria, String chosenOption, String reason, LocalDate reviewAt) {
        Decision d = new Decision();
        d.setUserId(userId);
        d.setTitle(title);
        if (options != null) d.setOptions(options);
        if (criteria != null) d.setCriteria(criteria);
        d.setChosenOption(chosenOption);
        d.setReason(reason);
        d.setReviewAt(reviewAt);
        return decisionRepo.save(d);
    }

    public List<HabitAuditItem> listHabitAudit(UUID userId) {
        return auditRepo.findAllByUserIdAndDeletedAtIsNullOrderByCreatedAtAsc(userId);
    }

    @Transactional
    public HabitAuditItem createHabitAuditItem(UUID userId, String name, String rating) {
        HabitAuditItem item = new HabitAuditItem();
        item.setUserId(userId);
        item.setName(name);
        item.setRating(rating != null ? rating.toUpperCase() : "NEUTRAL");
        return auditRepo.save(item);
    }

    @Override
    public List<GoalSummary> listActiveGoals(UUID userId) {
        return goalRepo.findAllByUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(userId).stream()
                .filter(g -> g.getStatus() == Goal.Status.ACTIVE)
                .map(g -> new GoalSummary(g.getId(), g.getLevel().name(), g.getTitle(), g.getStatus().name(), g.getProgress(), g.getDueDate()))
                .toList();
    }

    @Override
    public List<HabitSummary> listHabits(UUID userId) {
        return listHabitEntities(userId).stream()
                .map(h -> new HabitSummary(h.getId(), h.getTitle(), h.getStreakCurrent(), h.getStreakBest()))
                .toList();
    }

    @Override
    @Transactional
    public UUID createGoal(UUID userId, DraftGoalCommand command) {
        return createGoalEntity(userId, command).getId();
    }

    @Override
    @Transactional
    public UUID createTask(UUID userId, DraftTaskCommand command) {
        return createTaskEntity(userId, new TaskInput(
                command.goalId(), null, command.title(), null, command.dueDate(),
                null, command.durationMin(), 2, command.quadrant(), command.isBigRock(), false, null
        )).getId();
    }

    @Override
    @Transactional
    public UUID createHabit(UUID userId, DraftHabitCommand command) {
        return createHabitEntity(userId, new HabitInput(
                command.goalId(), null, command.title(), "BUILD", command.identityStatement(),
                null, command.cuePlace(), null, command.minimalVersion(), null, null, 1, null
        )).getId();
    }

    @Override
    public boolean ownsGoal(UUID userId, UUID goalId) {
        return goalRepo.findByIdAndUserIdAndDeletedAtIsNull(goalId, userId).isPresent();
    }

    /** A referenced goal must be the caller's own: ids of other users' data are refused. */
    private void requireOwnedGoal(UUID userId, UUID goalId, String field) {
        if (goalId != null && !ownsGoal(userId, goalId)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, field + ": maqsad topilmadi");
        }
    }

    private void requireOwnedRole(UUID userId, UUID roleId) {
        if (roleId != null && !profileApi.ownsRole(userId, roleId)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "roleId: rol topilmadi");
        }
    }

    private void requireOwnedArea(UUID userId, UUID areaId) {
        if (areaId != null && !profileApi.ownsLifeArea(userId, areaId)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "areaId: hayot sohasi topilmadi");
        }
    }

    private Goal requireGoal(UUID userId, UUID goalId) {
        return goalRepo.findByIdAndUserIdAndDeletedAtIsNull(goalId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Maqsad topilmadi"));
    }

    void recalculateGoalUpwards(UUID userId, UUID goalId) {
        UUID currentId = goalId;
        Set<UUID> visited = new HashSet<>();
        while (currentId != null && visited.add(currentId)) {
            Optional<Goal> opt = goalRepo.findByIdAndUserIdAndDeletedAtIsNull(currentId, userId);
            if (opt.isEmpty()) break;
            Goal goal = opt.get();
            List<Goal> children = goalRepo.findAllByUserIdAndParentIdAndDeletedAtIsNull(userId, currentId);
            List<Task> tasks = taskRepo.findAllByGoalIdAndDeletedAtIsNull(currentId);
            goal.setProgress(PlanningCalculator.computeWeightedGoalProgress(goal, children, tasks));
            saveGoal(goal);
            currentId = goal.getParentId();
        }
    }

    public record TaskInput(
            UUID goalId, UUID roleId, String title, String notes, LocalDate dueDate,
            LocalTime startTime, Integer durationMin, Integer priority, String quadrant,
            Boolean bigRock, Boolean mit, String rrule
    ) {}

    public record TaskPatch(
            String title, String notes, LocalDate dueDate, LocalTime startTime,
            Integer durationMin, String quadrant, Boolean bigRock, Boolean mit
    ) {}

    public record HabitInput(
            UUID goalId, UUID roleId, String title, String kind, String identityStatement,
            LocalTime cueTime, String cuePlace, UUID stackAfterHabitId, String minimalVersion,
            String bundleWith, String reward, Integer targetCount, String unit
    ) {}

    // --- Sync change feed: every write of a synced aggregate also appends to the user's change log. ---

    Goal saveGoal(Goal goal) {
        Goal saved = goalRepo.save(goal);
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("id", saved.getId().toString());
        p.put("parentId", str(saved.getParentId()));
        p.put("level", saved.getLevel().name());
        p.put("title", saved.getTitle());
        p.put("why", saved.getWhy());
        p.put("metricType", saved.getMetricType().name());
        p.put("startValue", saved.getStartValue());
        p.put("targetValue", saved.getTargetValue());
        p.put("currentValue", saved.getCurrentValue());
        p.put("progress", saved.getProgress());
        p.put("status", saved.getStatus().name());
        p.put("dueDate", str(saved.getDueDate()));
        publishSync(saved.getUserId(), "goal", saved.getId(), saved.getDeletedAt(), p);
        return saved;
    }

    Task saveTask(Task task) {
        Task saved = taskRepo.save(task);
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("id", saved.getId().toString());
        p.put("goalId", str(saved.getGoalId()));
        p.put("title", saved.getTitle());
        p.put("notes", saved.getNotes());
        p.put("dueDate", str(saved.getDueDate()));
        p.put("startTime", str(saved.getStartTime()));
        p.put("durationMin", saved.getDurationMin());
        p.put("quadrant", saved.getQuadrant().name());
        p.put("status", saved.getStatus().name());
        p.put("isBigRock", saved.isBigRock());
        p.put("isMit", saved.isMit());
        publishSync(saved.getUserId(), "task", saved.getId(), saved.getDeletedAt(), p);
        return saved;
    }

    Habit saveHabit(Habit habit) {
        Habit saved = habitRepo.save(habit);
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("id", saved.getId().toString());
        p.put("goalId", str(saved.getGoalId()));
        p.put("title", saved.getTitle());
        p.put("identityStatement", saved.getIdentityStatement());
        p.put("minimalVersion", saved.getMinimalVersion());
        p.put("cueTime", str(saved.getCueTime()));
        p.put("cuePlace", saved.getCuePlace());
        p.put("streakCurrent", saved.getStreakCurrent());
        p.put("streakBest", saved.getStreakBest());
        // The last day marked done; a device shows "done today" when it is its own today (AUD-006).
        p.put("lastDoneDate", saved.getId() == null ? null : habitLogRepo
                .findFirstByHabitIdAndStatusAndDeletedAtIsNullOrderByLogDateDesc(saved.getId(), HabitLog.Status.DONE)
                .map(l -> l.getLogDate().toString()).orElse(null));
        publishSync(saved.getUserId(), "habit", saved.getId(), saved.getDeletedAt(), p);
        return saved;
    }

    /** Weekly reviews sync to devices as entity {@code weekly_review} (AUD-010); other periods do not. */
    PlanPeriod savePlanPeriod(PlanPeriod period) {
        PlanPeriod saved = periodRepo.save(period);
        if (saved.getPeriodType() == PlanPeriod.PeriodType.WEEK) {
            publishSync(saved.getUserId(), WEEKLY_REVIEW, saved.getId(), saved.getDeletedAt(), weeklyReviewPayload(saved));
        }
        return saved;
    }

    static final String WEEKLY_REVIEW = "weekly_review";

    /** The review fields devices know; other keys in the review map stay server-side. */
    static final List<String> WEEKLY_REVIEW_TEXT_FIELDS = List.of("lesson", "influenceStep");
    static final List<String> WEEKLY_REVIEW_FLAG_FIELDS = List.of("physical", "mental", "social", "spiritual");

    static Map<String, Object> weeklyReviewPayload(PlanPeriod period) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("id", period.getId().toString());
        p.put("weekStart", period.getPeriodStart().toString());
        Map<String, Object> review = period.getReview() != null ? period.getReview() : Map.of();
        for (String f : WEEKLY_REVIEW_TEXT_FIELDS) {
            Object v = review.get(f);
            p.put(f, v == null ? "" : v.toString());
        }
        for (String f : WEEKLY_REVIEW_FLAG_FIELDS) {
            p.put(f, Boolean.TRUE.equals(review.get(f)));
        }
        return p;
    }

    void publishTaskCompleted(Task task) {
        events.publishEvent(new TaskCompletedEvent(task.getUserId(), task.getId(), task.getGoalId()));
    }

    private void publishSync(UUID userId, String entity, UUID id, Instant deletedAt, Map<String, Object> payload) {
        events.publishEvent(new SyncableChange(userId, entity, id, deletedAt != null ? "DELETE" : "UPSERT", payload));
    }

    private static String str(Object value) {
        return value == null ? null : value.toString();
    }
}
