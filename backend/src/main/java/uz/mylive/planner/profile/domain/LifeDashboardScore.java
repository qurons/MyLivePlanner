package uz.mylive.planner.profile.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import uz.mylive.planner.shared.domain.BaseEntity;

import java.time.Instant;
import java.util.UUID;

/**
 * FR-BOOK-01: Designing Your Life 4-gauge dashboard (Health, Work, Play, Love: 0..100).
 */
@Entity
@Table(name = "life_dashboard_scores")
public class LifeDashboardScore extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "health", nullable = false)
    private int health;

    @Column(name = "work", nullable = false)
    private int work;

    @Column(name = "play", nullable = false)
    private int play;

    @Column(name = "love", nullable = false)
    private int love;

    @Column(name = "assessed_at", nullable = false)
    private Instant assessedAt = Instant.now();

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public int getHealth() { return health; }
    public void setHealth(int health) { this.health = health; }
    public int getWork() { return work; }
    public void setWork(int work) { this.work = work; }
    public int getPlay() { return play; }
    public void setPlay(int play) { this.play = play; }
    public int getLove() { return love; }
    public void setLove(int love) { this.love = love; }
    public Instant getAssessedAt() { return assessedAt; }
    public void setAssessedAt(Instant assessedAt) { this.assessedAt = assessedAt; }
}
