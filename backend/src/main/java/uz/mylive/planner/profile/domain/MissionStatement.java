package uz.mylive.planner.profile.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import uz.mylive.planner.shared.domain.BaseEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * FR-BOOK-15: Personal Mission Statement ("80th birthday" exercise).
 */
@Entity
@Table(name = "mission_statements")
public class MissionStatement extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "text", nullable = false)
    private String text;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "core_values", nullable = false, columnDefinition = "jsonb")
    private List<String> coreValues = new ArrayList<>();

    @Column(name = "eulogy_answers_enc")
    private String eulogyAnswersEnc;

    @Column(name = "revision", nullable = false)
    private int revision = 1;

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public List<String> getCoreValues() { return coreValues; }
    public void setCoreValues(List<String> coreValues) { this.coreValues = coreValues; }
    public String getEulogyAnswersEnc() { return eulogyAnswersEnc; }
    public void setEulogyAnswersEnc(String eulogyAnswersEnc) { this.eulogyAnswersEnc = eulogyAnswersEnc; }
    public int getRevision() { return revision; }
    public void setRevision(int revision) { this.revision = revision; }
}
