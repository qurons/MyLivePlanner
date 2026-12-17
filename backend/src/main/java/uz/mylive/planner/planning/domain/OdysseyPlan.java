package uz.mylive.planner.planning.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import uz.mylive.planner.shared.domain.BaseEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "odyssey_plans")
public class OdysseyPlan extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "variant", nullable = false)
    private short variant;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "timeline", nullable = false, columnDefinition = "jsonb")
    private List<Map<String, Object>> timeline = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "questions", nullable = false, columnDefinition = "jsonb")
    private List<String> questions = new ArrayList<>();

    @Column(name = "resources", nullable = false)
    private short resources = 50;

    @Column(name = "likeability", nullable = false)
    private short likeability = 50;

    @Column(name = "confidence", nullable = false)
    private short confidence = 50;

    @Column(name = "coherence", nullable = false)
    private short coherence = 50;

    @Column(name = "is_chosen", nullable = false)
    private boolean chosen = false;

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public short getVariant() { return variant; }
    public void setVariant(short variant) { this.variant = variant; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public List<Map<String, Object>> getTimeline() { return timeline; }
    public void setTimeline(List<Map<String, Object>> timeline) { this.timeline = timeline; }
    public List<String> getQuestions() { return questions; }
    public void setQuestions(List<String> questions) { this.questions = questions; }
    public short getResources() { return resources; }
    public void setResources(short resources) { this.resources = resources; }
    public short getLikeability() { return likeability; }
    public void setLikeability(short likeability) { this.likeability = likeability; }
    public short getConfidence() { return confidence; }
    public void setConfidence(short confidence) { this.confidence = confidence; }
    public short getCoherence() { return coherence; }
    public void setCoherence(short coherence) { this.coherence = coherence; }
    public boolean isChosen() { return chosen; }
    public void setChosen(boolean chosen) { this.chosen = chosen; }
}
