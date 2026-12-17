package uz.mylive.planner.finance.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import uz.mylive.planner.shared.domain.UuidV7;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "exchange_rates")
public class ExchangeRate {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "rate_date", nullable = false)
    private LocalDate rateDate;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "rate_to_uzs", nullable = false, precision = 19, scale = 6)
    private BigDecimal rateToUzs;

    @Column(name = "source", nullable = false, length = 32)
    private String source = "CBU_UZ";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onPrePersist() {
        if (this.id == null) this.id = UuidV7.generate();
        if (this.createdAt == null) this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public LocalDate getRateDate() { return rateDate; }
    public void setRateDate(LocalDate rateDate) { this.rateDate = rateDate; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public BigDecimal getRateToUzs() { return rateToUzs; }
    public void setRateToUzs(BigDecimal rateToUzs) { this.rateToUzs = rateToUzs; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
}
