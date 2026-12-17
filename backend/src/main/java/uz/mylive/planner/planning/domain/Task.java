package uz.mylive.planner.planning.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import uz.mylive.planner.shared.domain.BaseEntity;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "tasks")
public class Task extends BaseEntity {

    public enum Status { TODO, IN_PROGRESS, DONE, CANCELLED }
    public enum Quadrant { Q1, Q2, Q3, Q4 }
    public enum TaskType { TASK, EXPERIMENT }

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "goal_id")
    private UUID goalId;

    @Column(name = "plan_period_id")
    private UUID planPeriodId;

    @Column(name = "parent_task_id")
    private UUID parentTaskId;

    @Column(name = "role_id")
    private UUID roleId;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "notes")
    private String notes;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "start_time")
    private LocalTime startTime;

    @Column(name = "duration_min")
    private Integer durationMin;

    @Column(name = "priority", nullable = false)
    private int priority = 2;

    @Enumerated(EnumType.STRING)
    @Column(name = "quadrant", nullable = false, length = 8)
    private Quadrant quadrant = Quadrant.Q2;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private Status status = Status.TODO;

    @Enumerated(EnumType.STRING)
    @Column(name = "task_type", nullable = false, length = 24)
    private TaskType taskType = TaskType.TASK;

    @Column(name = "is_big_rock", nullable = false)
    private boolean bigRock = false;

    @Column(name = "is_mit", nullable = false)
    private boolean mit = false;

    @Column(name = "energy_impact")
    private Short energyImpact;

    @Column(name = "engagement")
    private Short engagement;

    @Column(name = "rrule", length = 255)
    private String rrule;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "tags", nullable = false, columnDefinition = "jsonb")
    private List<String> tags = new ArrayList<>();

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public UUID getGoalId() { return goalId; }
    public void setGoalId(UUID goalId) { this.goalId = goalId; }
    public UUID getPlanPeriodId() { return planPeriodId; }
    public void setPlanPeriodId(UUID planPeriodId) { this.planPeriodId = planPeriodId; }
    public UUID getParentTaskId() { return parentTaskId; }
    public void setParentTaskId(UUID parentTaskId) { this.parentTaskId = parentTaskId; }
    public UUID getRoleId() { return roleId; }
    public void setRoleId(UUID roleId) { this.roleId = roleId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }
    public Integer getDurationMin() { return durationMin; }
    public void setDurationMin(Integer durationMin) { this.durationMin = durationMin; }
    public int getPriority() { return priority; }
    public void setPriority(int priority) { this.priority = priority; }
    public Quadrant getQuadrant() { return quadrant; }
    public void setQuadrant(Quadrant quadrant) { this.quadrant = quadrant; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public TaskType getTaskType() { return taskType; }
    public void setTaskType(TaskType taskType) { this.taskType = taskType; }
    public boolean isBigRock() { return bigRock; }
    public void setBigRock(boolean bigRock) { this.bigRock = bigRock; }
    public boolean isMit() { return mit; }
    public void setMit(boolean mit) { this.mit = mit; }
    public Short getEnergyImpact() { return energyImpact; }
    public void setEnergyImpact(Short energyImpact) { this.energyImpact = energyImpact; }
    public Short getEngagement() { return engagement; }
    public void setEngagement(Short engagement) { this.engagement = engagement; }
    public String getRrule() { return rrule; }
    public void setRrule(String rrule) { this.rrule = rrule; }
    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
}
