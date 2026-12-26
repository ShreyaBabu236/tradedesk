package com.tradedesk.service;

import com.tradedesk.domain.Enums.TradeSide;
import com.tradedesk.domain.Enums.TradeStatus;
import com.tradedesk.domain.Holding;
import com.tradedesk.repo.CashLedgerRepository;
import com.tradedesk.repo.HoldingRepository;
import com.tradedesk.repo.TradeRepository;
import com.tradedesk.web.Dtos.CashLedgerDto;
import com.tradedesk.web.Dtos.HoldingDto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HoldingService {

    private static final List<TradeStatus> OPEN_STATUSES = List.of(TradeStatus.BOOKED, TradeStatus.MATCHED);

    private final HoldingRepository holdingRepository;
    private final TradeRepository tradeRepository;
    private final CashLedgerRepository cashLedgerRepository;

    public HoldingService(
            HoldingRepository holdingRepository,
            TradeRepository tradeRepository,
            CashLedgerRepository cashLedgerRepository
    ) {
        this.holdingRepository = holdingRepository;
        this.tradeRepository = tradeRepository;
        this.cashLedgerRepository = cashLedgerRepository;
    }

    @Transactional(readOnly = true)
    public List<HoldingDto> listHoldings(String accountCode, String symbol) {
        return holdingRepository.findAllByOrderByAccountAccountCodeAscSecuritySymbolAsc().stream()
                .filter(h -> accountCode == null || accountCode.isBlank()
                        || h.getAccount().getAccountCode().equalsIgnoreCase(accountCode.trim()))
                .filter(h -> symbol == null || symbol.isBlank()
                        || h.getSecurity().getSymbol().equalsIgnoreCase(symbol.trim()))
                .map(this::mapWithPendingSell)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CashLedgerDto> listCashLedger(String accountCode) {
        return cashLedgerRepository.findAllByOrderByValueDateDescIdDesc().stream()
                .filter(e -> accountCode == null || accountCode.isBlank()
                        || e.getAccount().getAccountCode().equalsIgnoreCase(accountCode.trim()))
                .map(DtoMapper::toCashLedgerDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public BigDecimal getSettledQtyFromTradeHistoryAsOf(Long accountId, Long securityId, LocalDate asOfDate) {
        return tradeRepository.sumSettledQtyAsOf(accountId, securityId, asOfDate)
                .setScale(4, RoundingMode.HALF_UP);
    }

    private HoldingDto mapWithPendingSell(Holding h) {
        BigDecimal openPendingSell = tradeRepository.sumQuantityByAccountSecuritySideAndStatuses(
                h.getAccount().getId(), h.getSecurity().getId(), TradeSide.SELL, OPEN_STATUSES);
        return DtoMapper.toHoldingDto(h, openPendingSell);
    }
}
