package uz.mylive.planner.planning.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import uz.mylive.planner.shared.domain.BaseEntity;

import java.util.UUID;

@Entity
@Table(name = "habit_audit_items")
public class HabitAuditItem extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "rating", nullable = false, length = 16)
    private String rating = "NEUTRAL"; // PLUS, MINUS, NEUTRAL

    @Column(name = "converted_habit_id")
    private UUID convertedHabitId;

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getRating() { return rating; }
    public void setRating(String rating) { this.rating = rating; }
    public UUID getConvertedHabitId() { return convertedHabitId; }
    public void setConvertedHabitId(UUID convertedHabitId) { this.convertedHabitId = convertedHabitId; }
}
