package com.tradedesk.web;

import com.tradedesk.domain.Enums.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public class Dtos {

    public record AccountDto(
            Long id, String accountCode, String accountName,
            AccountType accountType, String currency, AccountStatus status,
            BigDecimal cashBalance
    ) {}

    public record SecurityDto(
            Long id, String symbol, String isin, String name,
            AssetClass assetClass, String currency, BigDecimal lastPrice, boolean active
    ) {}

    public record BookTradeRequest(
            String tradeRef,
            String accountCode,
            String symbol,
            String side,
            BigDecimal quantity,
            BigDecimal price,
            BigDecimal fees,
            String counterparty,
            LocalDate tradeDate,
            LocalDate settlementDate,
            String notes
    ) {}

    public record TradeActionRequest(String notes) {}

    public record TradeDto(
            Long id, String tradeRef,
            Long accountId, String accountCode, String accountName,
            Long securityId, String symbol, String securityName,
            TradeSide side, BigDecimal quantity, BigDecimal price, BigDecimal fees,
            BigDecimal grossAmount, BigDecimal netAmount,
            String counterparty, LocalDate tradeDate, LocalDate settlementDate,
            TradeStatus status, Instant settledAt, String notes, Instant createdAt
    ) {}

    public record RowErrorDto(int rowNumber, String tradeRef, String error) {}

    public record TradeUploadResult(
            int totalRows,
            int acceptedCount,
            int rejectedCount,
            List<TradeDto> acceptedTrades,
            List<RowErrorDto> errors
    ) {}

    public record HoldingDto(
            Long id,
            Long accountId, String accountCode, String accountName,
            Long securityId, String symbol, String securityName,
            BigDecimal settledQty, BigDecimal pendingQty, BigDecimal totalQty,
            BigDecimal openPendingSellQty, BigDecimal availableToSellQty,
            BigDecimal avgCost, BigDecimal lastPrice,
            BigDecimal marketValue, BigDecimal unrealizedPnl,
            Instant updatedAt
    ) {}

    public record CashLedgerDto(
            Long id, Long accountId, String accountCode,
            CashEntryType entryType, String currency, BigDecimal amount,
            LocalDate valueDate, ReferenceType referenceType, Long referenceId,
            Long reversalOfId, String description, Instant createdAt
    ) {}

    public record BreakDto(
            Long id, String breakRef, BreakType breakType,
            BreakSeverity severity, BreakStatus status,
            String tradeRef, String accountCode, String symbol, Long tradeId,
            BigDecimal internalValue, BigDecimal externalValue, BigDecimal difference,
            LocalDate detectedDate, String description, String resolutionNotes,
            Instant resolvedAt, Instant createdAt
    ) {}

    public record UpdateBreakRequest(BreakStatus status, String resolutionNotes) {}

    public record ReconciliationResult(
            LocalDate detectedDate,
            LocalDate scopeStart,
            LocalDate scopeEnd,
            int brokerRowCount,
            int matchedCount,
            int breaksCreated,
            int breaksUpdated,
            List<BreakDto> breaks
    ) {}

    public record CorporateActionDto(
            Long id, String actionRef, String symbol, String securityName,
            CorporateActionType actionType, LocalDate exDate, LocalDate recordDate, LocalDate payDate,
            BigDecimal cashRate, BigDecimal ratioNumerator, BigDecimal ratioDenominator,
            BigDecimal cashInLieuPrice, CorporateActionStatus status, String description,
            Instant appliedAt, Instant reversedAt, Instant createdAt
    ) {}

    public record CreateCorporateActionRequest(
            String actionRef,
            String symbol,
            String actionType,
            LocalDate exDate,
            LocalDate recordDate,
            LocalDate payDate,
            BigDecimal cashRate,
            BigDecimal ratioNumerator,
            BigDecimal ratioDenominator,
            BigDecimal cashInLieuPrice,
            String description
    ) {}

    public record ApplyCorporateActionRequest(BigDecimal cashInLieuPrice) {}

    public record CorporateActionPreviewLineDto(
            Long accountId,
            String accountCode,
            String accountName,
            BigDecimal eligibleQty,
            BigDecimal tradeSettledQty,
            BigDecimal priorCaDelta,
            BigDecimal newTotalRaw,
            BigDecimal roundedTotalQty,
            BigDecimal wholeShareDelta,
            BigDecimal fractionalQty,
            BigDecimal cashInLieuPrice,
            BigDecimal fractionalCashAmount,
            BigDecimal dividendCashAmount,
            BigDecimal totalCashCredit,
            BigDecimal prevAvgCost,
            BigDecimal newAvgCost,
            BigDecimal currentHoldingSettledQty,
            BigDecimal projectedHoldingSettledQty,
            boolean alreadyApplied
    ) {}

    public record CorporateActionPreviewDto(
            CorporateActionDto action,
            boolean hasFractions,
            boolean requiresCashInLieuPrice,
            BigDecimal effectiveCashInLieuPrice,
            boolean canApply,
            String applyBlockedReason,
            BigDecimal totalEligibleQty,
            BigDecimal totalWholeShareDelta,
            BigDecimal totalFractionalQty,
            BigDecimal totalFractionalCash,
            BigDecimal totalDividendCash,
            BigDecimal totalCashCredit,
            List<CorporateActionPreviewLineDto> lines
    ) {}

    public record CorporateActionApplicationDto(
            Long id,
            Long corporateActionId,
            String actionRef,
            String accountCode,
            String symbol,
            ApplicationEntryKind entryKind,
            LocalDate effectiveDate,
            BigDecimal eligibleQty,
            BigDecimal wholeShareDelta,
            BigDecimal fractionalQty,
            BigDecimal cashInLieuPrice,
            BigDecimal fractionalCashAmount,
            BigDecimal cashAmount,
            BigDecimal prevAvgCost,
            BigDecimal newAvgCost,
            Long reversalOfId,
            Instant createdAt
    ) {}

    public record CorporateActionReversePreviewDto(
            CorporateActionDto action,
            boolean canReverse,
            List<String> blockingReasons,
            BigDecimal totalShareDeltaReversal,
            BigDecimal totalCashReversal,
            List<CorporateActionApplicationDto> applicationsToReverse
    ) {}

    public record CorporateActionApplyResultDto(
            CorporateActionDto action,
            List<CorporateActionApplicationDto> applications
    ) {}

    public record DashboardDto(
            long totalTrades,
            long openTrades,
            long settledTrades,
            long failedOrCancelledTrades,
            long openBreaks,
            long totalHoldingsCount,
            BigDecimal totalMarketValue,
            BigDecimal totalNetCash,
            List<AccountDto> accounts,
            List<TradeDto> recentTrades,
            List<BreakDto> activeBreaks
    ) {}

    public record ApiError(String code, String message) {}
}
