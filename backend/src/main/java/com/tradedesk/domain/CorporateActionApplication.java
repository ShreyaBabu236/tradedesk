package com.tradedesk.domain;

import com.tradedesk.domain.Enums.ApplicationEntryKind;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "corporate_action_applications", uniqueConstraints = {
        @UniqueConstraint(name = "uq_ca_app_action_account_kind", columnNames = {"corporate_action_id", "account_id", "entry_kind"})
})
public class CorporateActionApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "corporate_action_id", nullable = false)
    private CorporateAction corporateAction;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "security_id", nullable = false)
    private Security security;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_kind", nullable = false, length = 16)
    private ApplicationEntryKind entryKind;

    @Column(name = "effective_date", nullable = false)
    private LocalDate effectiveDate;

    @Column(name = "eligible_qty", nullable = false, precision = 18, scale = 4)
    private BigDecimal eligibleQty;

    @Column(name = "whole_share_delta", nullable = false, precision = 18, scale = 0)
    private BigDecimal wholeShareDelta = BigDecimal.ZERO;

    @Column(name = "fractional_qty", nullable = false, precision = 18, scale = 6)
    private BigDecimal fractionalQty = BigDecimal.ZERO;

    @Column(name = "cash_in_lieu_price", precision = 18, scale = 6)
    private BigDecimal cashInLieuPrice;

    @Column(name = "fractional_cash_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal fractionalCashAmount = BigDecimal.ZERO;

    @Column(name = "cash_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal cashAmount = BigDecimal.ZERO;

    @Column(name = "prev_avg_cost", nullable = false, precision = 18, scale = 6)
    private BigDecimal prevAvgCost = BigDecimal.ZERO;

    @Column(name = "new_avg_cost", nullable = false, precision = 18, scale = 6)
    private BigDecimal newAvgCost = BigDecimal.ZERO;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reversal_of_id")
    private CorporateActionApplication reversalOf;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public CorporateAction getCorporateAction() { return corporateAction; }
    public void setCorporateAction(CorporateAction corporateAction) { this.corporateAction = corporateAction; }
    public Account getAccount() { return account; }
    public void setAccount(Account account) { this.account = account; }
    public Security getSecurity() { return security; }
    public void setSecurity(Security security) { this.security = security; }
    public ApplicationEntryKind getEntryKind() { return entryKind; }
    public void setEntryKind(ApplicationEntryKind entryKind) { this.entryKind = entryKind; }
    public LocalDate getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }
    public BigDecimal getEligibleQty() { return eligibleQty; }
    public void setEligibleQty(BigDecimal eligibleQty) { this.eligibleQty = eligibleQty; }
    public BigDecimal getWholeShareDelta() { return wholeShareDelta; }
    public void setWholeShareDelta(BigDecimal wholeShareDelta) { this.wholeShareDelta = wholeShareDelta; }
    public BigDecimal getFractionalQty() { return fractionalQty; }
    public void setFractionalQty(BigDecimal fractionalQty) { this.fractionalQty = fractionalQty; }
    public BigDecimal getCashInLieuPrice() { return cashInLieuPrice; }
    public void setCashInLieuPrice(BigDecimal cashInLieuPrice) { this.cashInLieuPrice = cashInLieuPrice; }
    public BigDecimal getFractionalCashAmount() { return fractionalCashAmount; }
    public void setFractionalCashAmount(BigDecimal fractionalCashAmount) { this.fractionalCashAmount = fractionalCashAmount; }
    public BigDecimal getCashAmount() { return cashAmount; }
    public void setCashAmount(BigDecimal cashAmount) { this.cashAmount = cashAmount; }
    public BigDecimal getPrevAvgCost() { return prevAvgCost; }
    public void setPrevAvgCost(BigDecimal prevAvgCost) { this.prevAvgCost = prevAvgCost; }
    public BigDecimal getNewAvgCost() { return newAvgCost; }
    public void setNewAvgCost(BigDecimal newAvgCost) { this.newAvgCost = newAvgCost; }
    public CorporateActionApplication getReversalOf() { return reversalOf; }
    public void setReversalOf(CorporateActionApplication reversalOf) { this.reversalOf = reversalOf; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
