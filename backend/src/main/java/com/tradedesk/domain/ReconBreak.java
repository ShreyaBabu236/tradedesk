package com.tradedesk.domain;

import com.tradedesk.domain.Enums.BreakSeverity;
import com.tradedesk.domain.Enums.BreakStatus;
import com.tradedesk.domain.Enums.BreakType;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "breaks")
public class ReconBreak {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "break_ref", nullable = false, unique = true, length = 32)
    private String breakRef;

    @Enumerated(EnumType.STRING)
    @Column(name = "break_type", nullable = false, length = 24)
    private BreakType breakType;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 16)
    private BreakSeverity severity = BreakSeverity.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private BreakStatus status = BreakStatus.OPEN;

    @Column(name = "trade_ref", length = 32)
    private String tradeRef;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "account_id")
    private Account account;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "security_id")
    private Security security;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trade_id")
    private Trade trade;

    @Column(name = "internal_value", nullable = false, precision = 18, scale = 6)
    private BigDecimal internalValue = BigDecimal.ZERO;

    @Column(name = "external_value", nullable = false, precision = 18, scale = 6)
    private BigDecimal externalValue = BigDecimal.ZERO;

    @Column(name = "difference", nullable = false, precision = 18, scale = 6)
    private BigDecimal difference = BigDecimal.ZERO;

    @Column(name = "detected_date", nullable = false)
    private LocalDate detectedDate;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "resolution_notes", length = 500)
    private String resolutionNotes;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getBreakRef() { return breakRef; }
    public void setBreakRef(String breakRef) { this.breakRef = breakRef; }
    public BreakType getBreakType() { return breakType; }
    public void setBreakType(BreakType breakType) { this.breakType = breakType; }
    public BreakSeverity getSeverity() { return severity; }
    public void setSeverity(BreakSeverity severity) { this.severity = severity; }
    public BreakStatus getStatus() { return status; }
    public void setStatus(BreakStatus status) { this.status = status; }
    public String getTradeRef() { return tradeRef; }
    public void setTradeRef(String tradeRef) { this.tradeRef = tradeRef; }
    public Account getAccount() { return account; }
    public void setAccount(Account account) { this.account = account; }
    public Security getSecurity() { return security; }
    public void setSecurity(Security security) { this.security = security; }
    public Trade getTrade() { return trade; }
    public void setTrade(Trade trade) { this.trade = trade; }
    public BigDecimal getInternalValue() { return internalValue; }
    public void setInternalValue(BigDecimal internalValue) { this.internalValue = internalValue; }
    public BigDecimal getExternalValue() { return externalValue; }
    public void setExternalValue(BigDecimal externalValue) { this.externalValue = externalValue; }
    public BigDecimal getDifference() { return difference; }
    public void setDifference(BigDecimal difference) { this.difference = difference; }
    public LocalDate getDetectedDate() { return detectedDate; }
    public void setDetectedDate(LocalDate detectedDate) { this.detectedDate = detectedDate; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getResolutionNotes() { return resolutionNotes; }
    public void setResolutionNotes(String resolutionNotes) { this.resolutionNotes = resolutionNotes; }
    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
