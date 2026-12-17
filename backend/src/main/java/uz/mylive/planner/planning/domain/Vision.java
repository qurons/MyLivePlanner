package uz.mylive.planner.planning.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import uz.mylive.planner.shared.domain.BaseEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "visions")
public class Vision extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "area_id")
    private UUID areaId;

    @Column(name = "statement", nullable = false)
    private String statement;

    @Column(name = "horizon_year", nullable = false)
    private int horizonYear;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "image_file_ids", nullable = false, columnDefinition = "jsonb")
    private List<UUID> imageFileIds = new ArrayList<>();

    @Column(name = "workview_text")
    private String workviewText;

    @Column(name = "lifeview_text")
    private String lifeviewText;

    @Column(name = "coherence_notes")
    private String coherenceNotes;

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public UUID getAreaId() { return areaId; }
    public void setAreaId(UUID areaId) { this.areaId = areaId; }
    public String getStatement() { return statement; }
    public void setStatement(String statement) { this.statement = statement; }
    public int getHorizonYear() { return horizonYear; }
    public void setHorizonYear(int horizonYear) { this.horizonYear = horizonYear; }
    public List<UUID> getImageFileIds() { return imageFileIds; }
    public void setImageFileIds(List<UUID> imageFileIds) { this.imageFileIds = imageFileIds; }
    public String getWorkviewText() { return workviewText; }
    public void setWorkviewText(String workviewText) { this.workviewText = workviewText; }
    public String getLifeviewText() { return lifeviewText; }
    public void setLifeviewText(String lifeviewText) { this.lifeviewText = lifeviewText; }
    public String getCoherenceNotes() { return coherenceNotes; }
    public void setCoherenceNotes(String coherenceNotes) { this.coherenceNotes = coherenceNotes; }
}
