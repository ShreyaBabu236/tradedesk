package com.tradedesk.service;

import com.tradedesk.domain.*;
import com.tradedesk.web.Dtos.*;
import java.math.BigDecimal;
import java.math.RoundingMode;

public final class DtoMapper {

    private DtoMapper() {}

    public static TradeDto toTradeDto(Trade t) {
        return new TradeDto(
                t.getId(),
                t.getTradeRef(),
                t.getAccount().getId(),
                t.getAccount().getAccountCode(),
                t.getAccount().getAccountName(),
                t.getSecurity().getId(),
                t.getSecurity().getSymbol(),
                t.getSecurity().getName(),
                t.getSide(),
                t.getQuantity(),
                t.getPrice(),
                t.getFees(),
                t.getGrossAmount(),
                t.getNetAmount(),
                t.getCounterparty(),
                t.getTradeDate(),
                t.getSettlementDate(),
                t.getStatus(),
                t.getSettledAt(),
                t.getNotes(),
                t.getCreatedAt()
        );
    }

    public static HoldingDto toHoldingDto(Holding h, BigDecimal openPendingSellQty) {
        BigDecimal settled = h.getSettledQty();
        BigDecimal pending = h.getPendingQty();
        BigDecimal total = settled.add(pending);
        BigDecimal available = settled.subtract(openPendingSellQty);
        BigDecimal lastPrice = h.getSecurity().getLastPrice();
        BigDecimal avgCost = h.getAvgCost();
        BigDecimal marketValue = settled.multiply(lastPrice).setScale(2, RoundingMode.HALF_UP);
        BigDecimal costBasis = settled.multiply(avgCost).setScale(2, RoundingMode.HALF_UP);
        BigDecimal unrealizedPnl = marketValue.subtract(costBasis);
        return new HoldingDto(
                h.getId(),
                h.getAccount().getId(),
                h.getAccount().getAccountCode(),
                h.getAccount().getAccountName(),
                h.getSecurity().getId(),
                h.getSecurity().getSymbol(),
                h.getSecurity().getName(),
                settled,
                pending,
                total,
                openPendingSellQty,
                available,
                avgCost,
                lastPrice,
                marketValue,
                unrealizedPnl,
                h.getUpdatedAt()
        );
    }

    public static CashLedgerDto toCashLedgerDto(CashLedgerEntry e) {
        return new CashLedgerDto(
                e.getId(),
                e.getAccount().getId(),
                e.getAccount().getAccountCode(),
                e.getEntryType(),
                e.getCurrency(),
                e.getAmount(),
                e.getValueDate(),
                e.getReferenceType(),
                e.getReferenceId(),
                e.getReversalOf() != null ? e.getReversalOf().getId() : null,
                e.getDescription(),
                e.getCreatedAt()
        );
    }

    public static BreakDto toBreakDto(ReconBreak b) {
        return new BreakDto(
                b.getId(),
                b.getBreakRef(),
                b.getBreakType(),
                b.getSeverity(),
                b.getStatus(),
                b.getTradeRef(),
                b.getAccount() != null ? b.getAccount().getAccountCode() : null,
                b.getSecurity() != null ? b.getSecurity().getSymbol() : null,
                b.getTrade() != null ? b.getTrade().getId() : null,
                b.getInternalValue(),
                b.getExternalValue(),
                b.getDifference(),
                b.getDetectedDate(),
                b.getDescription(),
                b.getResolutionNotes(),
                b.getResolvedAt(),
                b.getCreatedAt()
        );
    }

    public static AccountDto toAccountDto(Account a, BigDecimal cashBalance) {
        return new AccountDto(
                a.getId(),
                a.getAccountCode(),
                a.getAccountName(),
                a.getAccountType(),
                a.getCurrency(),
                a.getStatus(),
                cashBalance.setScale(2, RoundingMode.HALF_UP)
        );
    }

    public static SecurityDto toSecurityDto(Security s) {
        return new SecurityDto(
                s.getId(),
                s.getSymbol(),
                s.getIsin(),
                s.getName(),
                s.getAssetClass(),
                s.getCurrency(),
                s.getLastPrice(),
                s.isActive()
        );
    }

    public static CorporateActionDto toCorporateActionDto(CorporateAction ca) {
        return new CorporateActionDto(
                ca.getId(),
                ca.getActionRef(),
                ca.getSecurity().getSymbol(),
                ca.getSecurity().getName(),
                ca.getActionType(),
                ca.getExDate(),
                ca.getRecordDate(),
                ca.getPayDate(),
                ca.getCashRate(),
                ca.getRatioNumerator(),
                ca.getRatioDenominator(),
                ca.getCashInLieuPrice(),
                ca.getStatus(),
                ca.getDescription(),
                ca.getAppliedAt(),
                ca.getReversedAt(),
                ca.getCreatedAt()
        );
    }

    public static CorporateActionApplicationDto toCorporateActionApplicationDto(CorporateActionApplication a) {
        return new CorporateActionApplicationDto(
                a.getId(),
                a.getCorporateAction().getId(),
                a.getCorporateAction().getActionRef(),
                a.getAccount().getAccountCode(),
                a.getSecurity().getSymbol(),
                a.getEntryKind(),
                a.getEffectiveDate(),
                a.getEligibleQty(),
                a.getWholeShareDelta(),
                a.getFractionalQty(),
                a.getCashInLieuPrice(),
                a.getFractionalCashAmount(),
                a.getCashAmount(),
                a.getPrevAvgCost(),
                a.getNewAvgCost(),
                a.getReversalOf() != null ? a.getReversalOf().getId() : null,
                a.getCreatedAt()
        );
    }
}
