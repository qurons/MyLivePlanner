package uz.mylive.planner.finance.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import uz.mylive.planner.shared.domain.BaseEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "transactions")
public class Transaction extends BaseEntity {

    public enum Type { INCOME, EXPENSE, TRANSFER }

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 16)
    private Type type = Type.EXPENSE;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency = "UZS";

    @Column(name = "amount_base", nullable = false, precision = 19, scale = 2)
    private BigDecimal amountBase;

    @Column(name = "fx_rate", nullable = false, precision = 19, scale = 6)
    private BigDecimal fxRate = BigDecimal.ONE;

    @Column(name = "category_id")
    private UUID categoryId;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt = Instant.now();

    @Column(name = "note")
    private String note;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "tags", nullable = false, columnDefinition = "jsonb")
    private List<String> tags = new ArrayList<>();

    @Column(name = "goal_id")
    private UUID goalId;

    @Column(name = "transfer_account_id")
    private UUID transferAccountId;

    @Column(name = "receipt_file_id")
    private UUID receiptFileId;

    @Column(name = "source", nullable = false, length = 16)
    private String source = "MANUAL";

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public UUID getAccountId() { return accountId; }
    public void setAccountId(UUID accountId) { this.accountId = accountId; }
    public Type getType() { return type; }
    public void setType(Type type) { this.type = type; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public BigDecimal getAmountBase() { return amountBase; }
    public void setAmountBase(BigDecimal amountBase) { this.amountBase = amountBase; }
    public BigDecimal getFxRate() { return fxRate; }
    public void setFxRate(BigDecimal fxRate) { this.fxRate = fxRate; }
    public UUID getCategoryId() { return categoryId; }
    public void setCategoryId(UUID categoryId) { this.categoryId = categoryId; }
    public Instant getOccurredAt() { return occurredAt; }
    public void setOccurredAt(Instant occurredAt) { this.occurredAt = occurredAt; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags; }
    public UUID getGoalId() { return goalId; }
    public void setGoalId(UUID goalId) { this.goalId = goalId; }
    public UUID getTransferAccountId() { return transferAccountId; }
    public void setTransferAccountId(UUID transferAccountId) { this.transferAccountId = transferAccountId; }
    public UUID getReceiptFileId() { return receiptFileId; }
    public void setReceiptFileId(UUID receiptFileId) { this.receiptFileId = receiptFileId; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
}
