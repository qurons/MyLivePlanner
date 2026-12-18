package uz.mylive.planner.analytics.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.UUID;

/**
 * One row per user per UTC day on which the app talked to the server. Only the fact of activity is kept:
 * no screen, no content, no device. It feeds DAU/WAU/MAU and retention.
 */
@Entity
@Table(name = "analytics_daily_active")
public class DailyActiveUser {

    @EmbeddedId
    private Key id;

    protected DailyActiveUser() {
    }

    public DailyActiveUser(UUID userId, LocalDate day) {
        this.id = new Key(userId, day);
    }

    public UUID getUserId() { return id.userId; }
    public LocalDate getDay() { return id.day; }

    @Embeddable
    public static class Key implements Serializable {
        @Column(name = "user_id", nullable = false)
        private UUID userId;

        @Column(name = "active_day", nullable = false)
        private LocalDate day;

        protected Key() {
        }

        public Key(UUID userId, LocalDate day) {
            this.userId = userId;
            this.day = day;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && k.userId.equals(userId) && k.day.equals(day);
        }

        @Override
        public int hashCode() {
            return userId.hashCode() * 31 + day.hashCode();
        }
    }
}
