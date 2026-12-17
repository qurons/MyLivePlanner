package uz.mylive.planner.planning.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import uz.mylive.planner.shared.domain.BaseEntity;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "plan_periods")
public class PlanPeriod extends BaseEntity {

    public enum PeriodType { YEAR, QUARTER, MONTH, WEEK, DAY }

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "period_type", nullable = false, length = 16)
    private PeriodType periodType;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "priorities", nullable = false, columnDefinition = "jsonb")
    private List<String> priorities = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "review", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> review = new LinkedHashMap<>();

    @Column(name = "ai_summary")
    private String aiSummary;

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public PeriodType getPeriodType() { return periodType; }
    public void setPeriodType(PeriodType periodType) { this.periodType = periodType; }
    public LocalDate getPeriodStart() { return periodStart; }
    public void setPeriodStart(LocalDate periodStart) { this.periodStart = periodStart; }
    public List<String> getPriorities() { return priorities; }
    public void setPriorities(List<String> priorities) { this.priorities = priorities; }
    public Map<String, Object> getReview() { return review; }
    public void setReview(Map<String, Object> review) { this.review = review; }
    public String getAiSummary() { return aiSummary; }
    public void setAiSummary(String aiSummary) { this.aiSummary = aiSummary; }
}
