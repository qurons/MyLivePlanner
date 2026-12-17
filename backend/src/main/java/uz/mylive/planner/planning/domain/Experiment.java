package uz.mylive.planner.planning.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import uz.mylive.planner.shared.domain.BaseEntity;

import java.util.UUID;

@Entity
@Table(name = "experiments")
public class Experiment extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "odyssey_plan_id")
    private UUID odysseyPlanId;

    @Column(name = "question", nullable = false)
    private String question;

    @Column(name = "method", nullable = false, length = 24)
    private String method = "CONVERSATION";

    @Column(name = "who_where", length = 255)
    private String whoWhere;

    @Column(name = "result")
    private String result;

    @Column(name = "insight")
    private String insight;

    @Column(name = "status", nullable = false, length = 24)
    private String status = "PLANNED";

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public UUID getOdysseyPlanId() { return odysseyPlanId; }
    public void setOdysseyPlanId(UUID odysseyPlanId) { this.odysseyPlanId = odysseyPlanId; }
    public String getQuestion() { return question; }
    public void setQuestion(String question) { this.question = question; }
    public String getMethod() { return method; }
    public void setMethod(String method) { this.method = method; }
    public String getWhoWhere() { return whoWhere; }
    public void setWhoWhere(String whoWhere) { this.whoWhere = whoWhere; }
    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }
    public String getInsight() { return insight; }
    public void setInsight(String insight) { this.insight = insight; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
