package com.tradedesk.service;

import com.tradedesk.domain.Enums.BreakStatus;
import com.tradedesk.domain.Enums.TradeStatus;
import com.tradedesk.repo.*;
import com.tradedesk.web.Dtos.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    private final TradeRepository tradeRepository;
    private final ReconBreakRepository breakRepository;
    private final AccountRepository accountRepository;
    private final CashLedgerRepository cashLedgerRepository;
    private final HoldingService holdingService;

    public DashboardService(
            TradeRepository tradeRepository,
            ReconBreakRepository breakRepository,
            AccountRepository accountRepository,
            CashLedgerRepository cashLedgerRepository,
            HoldingService holdingService
    ) {
        this.tradeRepository = tradeRepository;
        this.breakRepository = breakRepository;
        this.accountRepository = accountRepository;
        this.cashLedgerRepository = cashLedgerRepository;
        this.holdingService = holdingService;
    }

    @Transactional(readOnly = true)
    public DashboardDto getDashboard() {
        long totalTrades = tradeRepository.count();
        long openTrades = tradeRepository.countByStatus(TradeStatus.BOOKED)
                + tradeRepository.countByStatus(TradeStatus.MATCHED);
        long settledTrades = tradeRepository.countByStatus(TradeStatus.SETTLED);
        long failedOrCancelled = tradeRepository.countByStatus(TradeStatus.FAILED)
                + tradeRepository.countByStatus(TradeStatus.CANCELLED);
        long openBreaks = breakRepository.countByStatusIn(List.of(BreakStatus.OPEN, BreakStatus.INVESTIGATING));

        List<HoldingDto> holdings = holdingService.listHoldings(null, null);
        BigDecimal totalMarketValue = holdings.stream()
                .map(HoldingDto::marketValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalNetCash = cashLedgerRepository.sumTotalBalance()
                .setScale(2, RoundingMode.HALF_UP);

        List<AccountDto> accounts = accountRepository.findAllByOrderByAccountCodeAsc().stream()
                .map(a -> DtoMapper.toAccountDto(a, cashLedgerRepository.sumBalanceByAccountId(a.getId())))
                .toList();

        List<TradeDto> recentTrades = tradeRepository.findAllByOrderByTradeDateDescIdDesc().stream()
                .limit(8)
                .map(DtoMapper::toTradeDto)
                .toList();

        List<BreakDto> activeBreaks = breakRepository.findAllByOrderByDetectedDateDescIdDesc().stream()
                .filter(b -> b.getStatus() == BreakStatus.OPEN || b.getStatus() == BreakStatus.INVESTIGATING)
                .limit(6)
                .map(DtoMapper::toBreakDto)
                .toList();

        return new DashboardDto(
                totalTrades, openTrades, settledTrades, failedOrCancelled,
                openBreaks, holdings.size(), totalMarketValue, totalNetCash,
                accounts, recentTrades, activeBreaks
        );
    }
}
