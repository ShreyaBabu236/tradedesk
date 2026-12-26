package com.tradedesk.domain;

import com.tradedesk.domain.Enums.CorporateActionStatus;
import com.tradedesk.domain.Enums.CorporateActionType;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "corporate_actions")
public class CorporateAction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "action_ref", nullable = false, unique = true, length = 32)
    private String actionRef;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "security_id", nullable = false)
    private Security security;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false, length = 24)
    private CorporateActionType actionType;

    @Column(name = "ex_date", nullable = false)
    private LocalDate exDate;

    @Column(name = "record_date", nullable = false)
    private LocalDate recordDate;

    @Column(name = "pay_date", nullable = false)
    private LocalDate payDate;

    @Column(name = "cash_rate", precision = 18, scale = 6)
    private BigDecimal cashRate;

    @Column(name = "ratio_numerator", precision = 12, scale = 4)
    private BigDecimal ratioNumerator;

    @Column(name = "ratio_denominator", precision = 12, scale = 4)
    private BigDecimal ratioDenominator;

    @Column(name = "cash_in_lieu_price", precision = 18, scale = 6)
    private BigDecimal cashInLieuPrice;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CorporateActionStatus status = CorporateActionStatus.ANNOUNCED;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "applied_at")
    private Instant appliedAt;

    @Column(name = "reversed_at")
    private Instant reversedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getActionRef() { return actionRef; }
    public void setActionRef(String actionRef) { this.actionRef = actionRef; }
    public Security getSecurity() { return security; }
    public void setSecurity(Security security) { this.security = security; }
    public CorporateActionType getActionType() { return actionType; }
    public void setActionType(CorporateActionType actionType) { this.actionType = actionType; }
    public LocalDate getExDate() { return exDate; }
    public void setExDate(LocalDate exDate) { this.exDate = exDate; }
    public LocalDate getRecordDate() { return recordDate; }
    public void setRecordDate(LocalDate recordDate) { this.recordDate = recordDate; }
    public LocalDate getPayDate() { return payDate; }
    public void setPayDate(LocalDate payDate) { this.payDate = payDate; }
    public BigDecimal getCashRate() { return cashRate; }
    public void setCashRate(BigDecimal cashRate) { this.cashRate = cashRate; }
    public BigDecimal getRatioNumerator() { return ratioNumerator; }
    public void setRatioNumerator(BigDecimal ratioNumerator) { this.ratioNumerator = ratioNumerator; }
    public BigDecimal getRatioDenominator() { return ratioDenominator; }
    public void setRatioDenominator(BigDecimal ratioDenominator) { this.ratioDenominator = ratioDenominator; }
    public BigDecimal getCashInLieuPrice() { return cashInLieuPrice; }
    public void setCashInLieuPrice(BigDecimal cashInLieuPrice) { this.cashInLieuPrice = cashInLieuPrice; }
    public CorporateActionStatus getStatus() { return status; }
    public void setStatus(CorporateActionStatus status) { this.status = status; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Instant getAppliedAt() { return appliedAt; }
    public void setAppliedAt(Instant appliedAt) { this.appliedAt = appliedAt; }
    public Instant getReversedAt() { return reversedAt; }
    public void setReversedAt(Instant reversedAt) { this.reversedAt = reversedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
