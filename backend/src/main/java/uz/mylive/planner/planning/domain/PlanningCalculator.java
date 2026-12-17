package uz.mylive.planner.planning.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Pure domain logic for goal cascade progress aggregation (FR-GOAL-03) and habit streak calculation (FR-HAB-02).
 */
public final class PlanningCalculator {

    private PlanningCalculator() {
    }

    public static BigDecimal computeWeightedGoalProgress(Goal goal, List<Goal> children, List<Task> tasks) {
        if (goal.getStatus() == Goal.Status.COMPLETED) {
            return new BigDecimal("100.00");
        }
        if (children != null && !children.isEmpty()) {
            BigDecimal weightedSum = BigDecimal.ZERO;
            BigDecimal totalWeight = BigDecimal.ZERO;
            for (Goal child : children) {
                if (child.getStatus() == Goal.Status.CANCELLED || child.getStatus() == Goal.Status.ARCHIVED) {
                    continue;
                }
                BigDecimal w = child.getWeight() != null && child.getWeight().compareTo(BigDecimal.ZERO) > 0
                        ? child.getWeight() : BigDecimal.ONE;
                weightedSum = weightedSum.add(child.getProgress().multiply(w));
                totalWeight = totalWeight.add(w);
            }
            if (totalWeight.compareTo(BigDecimal.ZERO) > 0) {
                return weightedSum.divide(totalWeight, 2, RoundingMode.HALF_UP);
            }
        }
        if (tasks != null && !tasks.isEmpty()) {
            long activeTasks = tasks.stream().filter(t -> t.getStatus() != Task.Status.CANCELLED).count();
            if (activeTasks > 0) {
                long doneTasks = tasks.stream().filter(t -> t.getStatus() == Task.Status.DONE).count();
                return BigDecimal.valueOf(doneTasks * 100.0 / activeTasks).setScale(2, RoundingMode.HALF_UP);
            }
        }
        return goal.computeMetricProgress();
    }

    /**
     * Computes consecutive streak ending on the latest DONE/FROZEN date (descending log list).
     */
    public static int computeCurrentStreak(List<HabitLog> logsDesc) {
        if (logsDesc == null || logsDesc.isEmpty()) {
            return 0;
        }
        int streak = 0;
        java.time.LocalDate expectedDate = null;
        for (HabitLog log : logsDesc) {
            if (log.getStatus() == HabitLog.Status.SKIPPED) {
                break;
            }
            if (expectedDate == null) {
                expectedDate = log.getLogDate();
                streak = 1;
            } else if (log.getLogDate().equals(expectedDate.minusDays(1))) {
                expectedDate = log.getLogDate();
                streak++;
            } else if (!log.getLogDate().equals(expectedDate)) {
                break;
            }
        }
        return streak;
    }
}
