package uz.mylive.planner.planning.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface PlanningApi {

    /** True when the goal exists, is not deleted and belongs to the user. */
    boolean ownsGoal(UUID userId, UUID goalId);

    record GoalSummary(UUID id, String level, String title, String status, BigDecimal progress, LocalDate dueDate) {}

    record HabitSummary(UUID id, String title, int streakCurrent, int streakBest) {}

    record DraftGoalCommand(
            UUID parentId,
            String level,
            String title,
            String why,
            String metricType,
            BigDecimal startValue,
            BigDecimal targetValue,
            String unit,
            LocalDate dueDate,
            String source
    ) {}

    record DraftTaskCommand(
            UUID goalId,
            String title,
            LocalDate dueDate,
            Integer durationMin,
            String quadrant,
            boolean isBigRock
    ) {}

    record DraftHabitCommand(
            UUID goalId,
            String title,
            String identityStatement,
            String minimalVersion,
            String cuePlace
    ) {}

    List<GoalSummary> listActiveGoals(UUID userId);

    List<HabitSummary> listHabits(UUID userId);

    UUID createGoal(UUID userId, DraftGoalCommand command);

    UUID createTask(UUID userId, DraftTaskCommand command);

    UUID createHabit(UUID userId, DraftHabitCommand command);
}
