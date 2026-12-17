package uz.mylive.planner.planning.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import uz.mylive.planner.shared.domain.BaseEntity;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "habit_logs")
public class HabitLog extends BaseEntity {

    public enum Status { DONE, SKIPPED, FROZEN }

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "habit_id", nullable = false)
    private UUID habitId;

    @Column(name = "log_date", nullable = false)
    private LocalDate logDate;

    @Column(name = "count", nullable = false)
    private int count = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private Status status = Status.DONE;

    @Column(name = "note")
    private String note;

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public UUID getHabitId() { return habitId; }
    public void setHabitId(UUID habitId) { this.habitId = habitId; }
    public LocalDate getLogDate() { return logDate; }
    public void setLogDate(LocalDate logDate) { this.logDate = logDate; }
    public int getCount() { return count; }
    public void setCount(int count) { this.count = count; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
