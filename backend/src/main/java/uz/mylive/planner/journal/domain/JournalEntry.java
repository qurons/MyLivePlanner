package uz.mylive.planner.journal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import uz.mylive.planner.shared.domain.BaseEntity;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "journal_entries")
public class JournalEntry extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;

    @Column(name = "mood")
    private Short mood;

    @Column(name = "content_enc", nullable = false)
    private String contentEnc;

    @Column(name = "gratitude_enc")
    private String gratitudeEnc;

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public LocalDate getEntryDate() { return entryDate; }
    public void setEntryDate(LocalDate entryDate) { this.entryDate = entryDate; }
    public Short getMood() { return mood; }
    public void setMood(Short mood) { this.mood = mood; }
    public String getContentEnc() { return contentEnc; }
    public void setContentEnc(String contentEnc) { this.contentEnc = contentEnc; }
    public String getGratitudeEnc() { return gratitudeEnc; }
    public void setGratitudeEnc(String gratitudeEnc) { this.gratitudeEnc = gratitudeEnc; }
}
