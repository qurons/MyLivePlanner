package uz.mylive.planner.planning.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import uz.mylive.planner.shared.domain.BaseEntity;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "decisions")
public class Decision extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "options", nullable = false, columnDefinition = "jsonb")
    private List<Map<String, Object>> options = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "criteria", nullable = false, columnDefinition = "jsonb")
    private List<Map<String, Object>> criteria = new ArrayList<>();

    @Column(name = "chosen_option", length = 255)
    private String chosenOption;

    @Column(name = "reason")
    private String reason;

    @Column(name = "review_at")
    private LocalDate reviewAt;

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public List<Map<String, Object>> getOptions() { return options; }
    public void setOptions(List<Map<String, Object>> options) { this.options = options; }
    public List<Map<String, Object>> getCriteria() { return criteria; }
    public void setCriteria(List<Map<String, Object>> criteria) { this.criteria = criteria; }
    public String getChosenOption() { return chosenOption; }
    public void setChosenOption(String chosenOption) { this.chosenOption = chosenOption; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public LocalDate getReviewAt() { return reviewAt; }
    public void setReviewAt(LocalDate reviewAt) { this.reviewAt = reviewAt; }
}
