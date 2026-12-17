package uz.mylive.planner.planning.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import uz.mylive.planner.shared.domain.BaseEntity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "goals")
public class Goal extends BaseEntity {

    public enum Level { VISION, LONG_TERM, YEARLY, QUARTERLY, MONTHLY, WEEKLY }
    public enum MetricType { NUMBER, PERCENT, BOOLEAN, AMOUNT }
    public enum Status { DRAFT, ACTIVE, PAUSED, COMPLETED, CANCELLED, ARCHIVED }

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "parent_id")
    private UUID parentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "level", nullable = false, length = 24)
    private Level level = Level.YEARLY;

    @Column(name = "area_id")
    private UUID areaId;

    @Column(name = "role_id")
    private UUID roleId;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description")
    private String description;

    @Column(name = "why")
    private String why;

    @Enumerated(EnumType.STRING)
    @Column(name = "metric_type", nullable = false, length = 24)
    private MetricType metricType = MetricType.PERCENT;

    @Column(name = "start_value", nullable = false, precision = 19, scale = 4)
    private BigDecimal startValue = BigDecimal.ZERO;

    @Column(name = "target_value", nullable = false, precision = 19, scale = 4)
    private BigDecimal targetValue = new BigDecimal("100");

    @Column(name = "current_value", nullable = false, precision = 19, scale = 4)
    private BigDecimal currentValue = BigDecimal.ZERO;

    @Column(name = "unit", length = 32)
    private String unit;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private Status status = Status.ACTIVE;

    @Column(name = "priority", nullable = false)
    private int priority = 2;

    @Column(name = "weight", nullable = false, precision = 5, scale = 2)
    private BigDecimal weight = BigDecimal.ONE;

    @Column(name = "progress", nullable = false, precision = 5, scale = 2)
    private BigDecimal progress = BigDecimal.ZERO;

    @Column(name = "source", nullable = false, length = 24)
    private String source = "USER";

    /**
     * Computes progress percentage (0.00 - 100.00) from start/target/current metric values.
     */
    public BigDecimal computeMetricProgress() {
        if (status == Status.COMPLETED) {
            return new BigDecimal("100.00");
        }
        BigDecimal span = targetValue.subtract(startValue);
        if (span.compareTo(BigDecimal.ZERO) == 0) {
            return currentValue.compareTo(targetValue) >= 0 ? new BigDecimal("100.00") : BigDecimal.ZERO;
        }
        BigDecimal ratio = currentValue.subtract(startValue)
                .divide(span, 4, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
        if (ratio.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (ratio.compareTo(new BigDecimal("100")) > 0) {
            return new BigDecimal("100.00");
        }
        return ratio.setScale(2, RoundingMode.HALF_UP);
    }

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public UUID getParentId() { return parentId; }
    public void setParentId(UUID parentId) { this.parentId = parentId; }
    public Level getLevel() { return level; }
    public void setLevel(Level level) { this.level = level; }
    public UUID getAreaId() { return areaId; }
    public void setAreaId(UUID areaId) { this.areaId = areaId; }
    public UUID getRoleId() { return roleId; }
    public void setRoleId(UUID roleId) { this.roleId = roleId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getWhy() { return why; }
    public void setWhy(String why) { this.why = why; }
    public MetricType getMetricType() { return metricType; }
    public void setMetricType(MetricType metricType) { this.metricType = metricType; }
    public BigDecimal getStartValue() { return startValue; }
    public void setStartValue(BigDecimal startValue) { this.startValue = startValue; }
    public BigDecimal getTargetValue() { return targetValue; }
    public void setTargetValue(BigDecimal targetValue) { this.targetValue = targetValue; }
    public BigDecimal getCurrentValue() { return currentValue; }
    public void setCurrentValue(BigDecimal currentValue) { this.currentValue = currentValue; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public int getPriority() { return priority; }
    public void setPriority(int priority) { this.priority = priority; }
    public BigDecimal getWeight() { return weight; }
    public void setWeight(BigDecimal weight) { this.weight = weight; }
    public BigDecimal getProgress() { return progress; }
    public void setProgress(BigDecimal progress) { this.progress = progress; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
}
