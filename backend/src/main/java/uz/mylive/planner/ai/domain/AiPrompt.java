package uz.mylive.planner.ai.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import uz.mylive.planner.shared.domain.UuidV7;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ai_prompts")
public class AiPrompt {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "prompt_key", nullable = false, length = 64)
    private String promptKey;

    @Column(name = "locale", nullable = false, length = 16)
    private String locale = "uz-Latn";

    @Column(name = "version", nullable = false)
    private int version = 1;

    @Column(name = "text", nullable = false)
    private String text;

    @Column(name = "model", nullable = false, length = 64)
    private String model = "claude-sonnet-5-5";

    @Column(name = "traffic_pct", nullable = false)
    private int trafficPct = 100;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onPrePersist() {
        if (id == null) id = UuidV7.generate();
        if (createdAt == null) createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getPromptKey() { return promptKey; }
    public void setPromptKey(String promptKey) { this.promptKey = promptKey; }
    public String getLocale() { return locale; }
    public void setLocale(String locale) { this.locale = locale; }
    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public int getTrafficPct() { return trafficPct; }
    public void setTrafficPct(int trafficPct) { this.trafficPct = trafficPct; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
