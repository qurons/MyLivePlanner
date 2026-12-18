package uz.mylive.planner.analytics.api;

/**
 * Aggregate product metrics for the free launch (audit FREE-004). Only counts and ratios leave this module:
 * no user ids, and no task, goal, note or money content is ever collected.
 */
public interface AnalyticsApi {

    /**
     * @param activationRate share of users who signed up in the last 30 days and completed at least one task
     * @param retentionD1    share of the sign-up cohort active again 1 day after sign-up (null until there is a cohort)
     * @param cohortSize     users in the 30-day sign-up window the rates are based on
     */
    record ProductSummary(
            long dau, long wau, long mau,
            long signups30d, long cohortSize,
            Double activationRate,
            Double retentionD1, Double retentionD7, Double retentionD30,
            long tasksCompleted7d, Double tasksCompletedPerWau
    ) {}

    ProductSummary productSummary();
}
