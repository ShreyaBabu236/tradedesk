package com.tradedesk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tradedesk.domain.Account;
import com.tradedesk.domain.CorporateAction;
import com.tradedesk.domain.CorporateActionApplication;
import com.tradedesk.domain.Enums.*;
import com.tradedesk.domain.Holding;
import com.tradedesk.domain.Security;
import com.tradedesk.repo.*;
import com.tradedesk.service.*;
import com.tradedesk.web.Dtos.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class TradeAndReconIntegrationTest {

    @Autowired private TradeService tradeService;
    @Autowired private ReconciliationService reconciliationService;
    @Autowired private HoldingService holdingService;
    @Autowired private HoldingRepository holdingRepository;
    @Autowired private TradeRepository tradeRepository;
    @Autowired private CashLedgerRepository cashLedgerRepository;
    @Autowired private AccountRepository accountRepository;
    @Autowired private SecurityRepository securityRepository;
    @Autowired private CorporateActionRepository corporateActionRepository;
    @Autowired private CorporateActionApplicationRepository applicationRepository;

    @Test
    void seededHoldingsMatchSettledTradeHistoryExactly() {
        List<Holding> holdings = holdingRepository.findAll();
        assertThat(holdings).isNotEmpty();

        for (Holding h : holdings) {
            BigDecimal historyQty = holdingService.getSettledQtyFromTradeHistoryAsOf(
                    h.getAccount().getId(), h.getSecurity().getId(), LocalDate.of(2026, 12, 31));
            assertThat(h.getSettledQty())
                    .as("Holding %s/%s settled_qty must match settled trades",
                            h.getAccount().getAccountCode(), h.getSecurity().getSymbol())
                    .isEqualByComparingTo(historyQty);
        }

        // Verify ACC-1001 AAPL = 200 + 100 - 50 = 250 @ avg_cost 225.000000
        Account acc1 = accountRepository.findByAccountCodeIgnoreCase("ACC-1001").orElseThrow();
        Security aapl = securityRepository.findBySymbolIgnoreCase("AAPL").orElseThrow();
        Holding acc1Aapl = holdingRepository.findByAccountIdAndSecurityId(acc1.getId(), aapl.getId()).orElseThrow();
        assertThat(acc1Aapl.getSettledQty()).isEqualByComparingTo("250.0000");
        assertThat(acc1Aapl.getAvgCost()).isEqualByComparingTo("225.000000");

        // Verify cash_ledger contains only TRADE_SETTLEMENT rows (no deposits/withdrawals/coupons)
        assertThat(cashLedgerRepository.findAll())
                .isNotEmpty()
                .allMatch(e -> e.getEntryType() == CashEntryType.TRADE_SETTLEMENT);
    }

    @Test
    void bookTradeComputesTPlus1SkippingWeekendAndUpdatesPendingAndSettlesCleanly() {
        BigDecimal cashBefore = cashLedgerRepository.sumBalanceByAccountId(
                accountRepository.findByAccountCodeIgnoreCase("ACC-1004").orElseThrow().getId());

        // Friday trade with null settlement_date -> Monday 2026-12-28
        TradeDto booked = tradeService.bookTrade(new BookTradeRequest(
                "TRD-TEST-BUY-1", "ACC-1004", "SPY", "BUY",
                new BigDecimal("10.0000"), new BigDecimal("595.125000"), new BigDecimal("3.25"),
                "Goldman Sachs", LocalDate.of(2026, 12, 25), null, "Weekend T+1 test"
        ));

        assertThat(booked.status()).isEqualTo(TradeStatus.BOOKED);
        assertThat(booked.settlementDate()).isEqualTo(LocalDate.of(2026, 12, 28));
        assertThat(booked.grossAmount()).isEqualByComparingTo("5951.25");
        assertThat(booked.netAmount()).isEqualByComparingTo("5954.50");

        TradeDto matched = tradeService.matchTrade(booked.id());
        assertThat(matched.status()).isEqualTo(TradeStatus.MATCHED);

        TradeDto settled = tradeService.settleTrade(matched.id());
        assertThat(settled.status()).isEqualTo(TradeStatus.SETTLED);

        HoldingDto holding = holdingService.listHoldings("ACC-1004", "SPY").getFirst();
        assertThat(holding.settledQty()).isEqualByComparingTo("10.0000");
        assertThat(holding.pendingQty()).isEqualByComparingTo("0.0000");
        assertThat(holding.avgCost()).isEqualByComparingTo("595.125000");

        BigDecimal cashAfter = cashLedgerRepository.sumBalanceByAccountId(booked.accountId());
        assertThat(cashAfter).isEqualByComparingTo(cashBefore.subtract(new BigDecimal("5954.50")));
    }

    @Test
    void bookTradeRejectsDuplicateRefWeekendSettlementAndOversell() {
        // Duplicate ref against seed
        assertThatThrownBy(() -> tradeService.bookTrade(new BookTradeRequest(
                "TRD-20261215-0001", "ACC-1001", "AAPL", "BUY",
                new BigDecimal("1"), new BigDecimal("240"), BigDecimal.ZERO,
                "Goldman Sachs", LocalDate.of(2026, 12, 24), null, null
        )))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already exists");

        // Explicit Saturday settlement date
        assertThatThrownBy(() -> tradeService.bookTrade(new BookTradeRequest(
                "TRD-TEST-WKND", "ACC-1001", "AAPL", "BUY",
                new BigDecimal("1"), new BigDecimal("240"), BigDecimal.ZERO,
                "Goldman Sachs", LocalDate.of(2026, 12, 25), LocalDate.of(2026, 12, 26), null
        )))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("weekend");

        // Oversell on ACC-1002 AAPL (only 5 settled)
        assertThatThrownBy(() -> tradeService.bookTrade(new BookTradeRequest(
                "TRD-TEST-OVERSELL", "ACC-1002", "AAPL", "SELL",
                new BigDecimal("6"), new BigDecimal("240"), BigDecimal.ZERO,
                "Morgan Stanley", LocalDate.of(2026, 12, 24), null, null
        )))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Oversell");

        // Oversell accounting for open pending sell: ACC-1002 NVDA has 150 settled and 20 pending sell -> 130 available
        assertThatThrownBy(() -> tradeService.bookTrade(new BookTradeRequest(
                "TRD-TEST-OVERSELL-PEND", "ACC-1002", "NVDA", "SELL",
                new BigDecimal("131"), new BigDecimal("136"), BigDecimal.ZERO,
                "Morgan Stanley", LocalDate.of(2026, 12, 24), null, null
        )))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Oversell");
    }

    @Test
    void tradeCsvUploadValidatesFieldsDuplicatesIntraCsvOversellAndTPlus1() {
        String csv = """
                trade_ref,account_code,symbol,side,quantity,price,fees,counterparty,trade_date,settlement_date,notes
                TRD-UP-1,ACC-1001,SPY,BUY,15.0000,594.250000,4.50,Goldman Sachs,2026-12-25,,Valid Friday T+1
                TRD-UP-2,ACC-1002,AAPL,SELL,2.0000,242.500000,1.50,Morgan Stanley,2026-12-24,,Valid partial sell
                TRD-UP-2,ACC-1002,AAPL,SELL,1.0000,242.500000,1.50,Morgan Stanley,2026-12-24,,Dup in CSV
                TRD-20261215-0001,ACC-1001,AAPL,BUY,10.0000,220.000000,2.00,Goldman Sachs,2026-12-24,,Dup in DB
                TRD-UP-3,ACC-1002,AAPL,SELL,4.0000,242.500000,1.50,Morgan Stanley,2026-12-24,,Intra-CSV oversell
                TRD-UP-4,ACC-1001,MSFT,BUY,5.0000,420.000000,2.00,Citadel Sec,2026-12-25,2026-12-26,Weekend settle
                TRD-UP-5,ACC-1001,UNKNOWN,BUY,5.0000,100.000000,1.00,Citadel Sec,2026-12-24,,Bad symbol
                TRD-UP-6,ACC-1001,JPM,BUY,-3.0000,245.000000,1.00,Citadel Sec,2026-12-24,,Negative qty
                """;
        MockMultipartFile file = new MockMultipartFile(
                "file", "trades.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        TradeUploadResult result = tradeService.uploadTradesCsv(file);

        assertThat(result.totalRows()).isEqualTo(8);
        assertThat(result.acceptedCount()).isEqualTo(2);
        assertThat(result.rejectedCount()).isEqualTo(6);
        assertThat(result.acceptedTrades().getFirst().settlementDate()).isEqualTo(LocalDate.of(2026, 12, 28));
        assertThat(result.errors()).extracting(RowErrorDto::rowNumber).containsExactly(3, 4, 5, 6, 7, 8);
        assertThat(result.errors().get(0).error()).contains("Duplicate");
        assertThat(result.errors().get(1).error()).contains("already exists");
        assertThat(result.errors().get(2).error()).contains("Oversell");
        assertThat(result.errors().get(3).error()).contains("weekend");
        assertThat(result.errors().get(4).error()).contains("Security not found");
        assertThat(result.errors().get(5).error()).contains("greater than 0");
    }

    @Test
    void brokerCsvReconciliationFlagsMissingTradesQtyAndPriceMismatches() {
        String brokerCsv = """
                trade_ref,account_code,symbol,side,quantity,price,trade_date,settlement_date
                TRD-20261221-0003,ACC-1001,AAPL,SELL,50.0000,240.000000,2026-12-21,2026-12-22
                TRD-20261222-0007,ACC-1003,JPM,BUY,125.0000,241.250000,2026-12-22,2026-12-23
                TRD-20261222-0008,ACC-1003,SPY,BUY,60.0000,591.500000,2026-12-22,2026-12-23
                TRD-20261224-0010,ACC-1001,MSFT,BUY,25.0000,418.000000,2026-12-24,2026-12-25
                TRD-BRK-ONLY-99,ACC-1001,AAPL,BUY,10.0000,241.000000,2026-12-22,2026-12-23
                """;
        MockMultipartFile file = new MockMultipartFile(
                "file", "broker.csv", "text/csv", brokerCsv.getBytes(StandardCharsets.UTF_8));

        ReconciliationResult recon = reconciliationService.reconcileBrokerCsv(file, LocalDate.of(2026, 12, 26));

        assertThat(recon.brokerRowCount()).isEqualTo(5);
        assertThat(recon.matchedCount()).isEqualTo(2);
        assertThat(recon.breaksCreated()).isEqualTo(4);
        assertThat(recon.breaks()).extracting(BreakDto::breakType).containsExactlyInAnyOrder(
                BreakType.QUANTITY_MISMATCH,
                BreakType.PRICE_MISMATCH,
                BreakType.MISSING_INTERNAL,
                BreakType.MISSING_BROKER
        );

        BreakDto qtyBreak = recon.breaks().stream().filter(b -> b.breakType() == BreakType.QUANTITY_MISMATCH).findFirst().orElseThrow();
        assertThat(qtyBreak.difference()).isEqualByComparingTo("-5.000000");

        BreakDto priceBreak = recon.breaks().stream().filter(b -> b.breakType() == BreakType.PRICE_MISMATCH).findFirst().orElseThrow();
        assertThat(priceBreak.difference()).isEqualByComparingTo("-1.500000");

        BreakDto missingBroker = recon.breaks().stream().filter(b -> b.breakType() == BreakType.MISSING_BROKER).findFirst().orElseThrow();
        assertThat(missingBroker.tradeRef()).isEqualTo("TRD-20261223-0009");

        // Re-uploading the same broker CSV updates existing open breaks instead of duplicating them
        ReconciliationResult secondRun = reconciliationService.reconcileBrokerCsv(file, LocalDate.of(2026, 12, 26));
        assertThat(secondRun.breaksCreated()).isZero();
        assertThat(secondRun.breaksUpdated()).isEqualTo(4);

        // Resolve one break
        BreakDto resolved = reconciliationService.updateBreak(
                qtyBreak.id(), new UpdateBreakRequest(BreakStatus.RESOLVED, "Confirmed allocation with broker"));
        assertThat(resolved.status()).isEqualTo(BreakStatus.RESOLVED);
        assertThat(resolved.resolvedAt()).isNotNull();
    }

    @Test
    void failAndCancelReversePendingQtyWithoutTouchingCash() {
        TradeDto trade = tradeService.bookTrade(new BookTradeRequest(
                "TRD-CANCEL-1", "ACC-1003", "JPM", "SELL",
                new BigDecimal("10.0000"), new BigDecimal("246.000000"), BigDecimal.ZERO,
                "Citadel Sec", LocalDate.of(2026, 12, 24), null, null
        ));
        HoldingDto afterBook = holdingService.listHoldings("ACC-1003", "JPM").getFirst();
        assertThat(afterBook.pendingQty()).isEqualByComparingTo("-10.0000");
        assertThat(afterBook.availableToSellQty()).isEqualByComparingTo("110.0000");

        TradeDto cancelled = tradeService.cancelTrade(trade.id(), "Client cancelled");
        assertThat(cancelled.status()).isEqualTo(TradeStatus.CANCELLED);

        HoldingDto afterCancel = holdingService.listHoldings("ACC-1003", "JPM").getFirst();
        assertThat(afterCancel.pendingQty()).isEqualByComparingTo("0.0000");
        assertThat(afterCancel.availableToSellQty()).isEqualByComparingTo("120.0000");
    }

    @Test
    void corporateActionApplicationUniqueConstraintBlocksDuplicatePerAccount() {
        Account acc = accountRepository.findByAccountCodeIgnoreCase("ACC-1002").orElseThrow();
        Security aapl = securityRepository.findBySymbolIgnoreCase("AAPL").orElseThrow();

        CorporateAction ca = new CorporateAction();
        ca.setActionRef("CA-UQ-TEST");
        ca.setSecurity(aapl);
        ca.setActionType(CorporateActionType.STOCK_SPLIT);
        ca.setExDate(LocalDate.of(2026, 12, 28));
        ca.setRecordDate(LocalDate.of(2026, 12, 29));
        ca.setPayDate(LocalDate.of(2026, 12, 30));
        ca.setRatioNumerator(new BigDecimal("1.0000"));
        ca.setRatioDenominator(new BigDecimal("2.0000"));
        ca.setCashInLieuPrice(new BigDecimal("480.000000"));
        ca = corporateActionRepository.saveAndFlush(ca);

        CorporateActionApplication first = new CorporateActionApplication();
        first.setCorporateAction(ca);
        first.setAccount(acc);
        first.setSecurity(aapl);
        first.setEntryKind(ApplicationEntryKind.APPLY);
        first.setEffectiveDate(ca.getRecordDate());
        first.setEligibleQty(new BigDecimal("5.0000"));
        first.setWholeShareDelta(new BigDecimal("-3"));
        first.setFractionalQty(new BigDecimal("0.500000"));
        first.setCashInLieuPrice(new BigDecimal("480.000000"));
        first.setFractionalCashAmount(new BigDecimal("240.00"));
        first.setPrevAvgCost(new BigDecimal("230.000000"));
        first.setNewAvgCost(new BigDecimal("460.000000"));
        applicationRepository.saveAndFlush(first);

        CorporateActionApplication duplicate = new CorporateActionApplication();
        duplicate.setCorporateAction(ca);
        duplicate.setAccount(acc);
        duplicate.setSecurity(aapl);
        duplicate.setEntryKind(ApplicationEntryKind.APPLY);
        duplicate.setEffectiveDate(ca.getRecordDate());
        duplicate.setEligibleQty(new BigDecimal("5.0000"));
        duplicate.setWholeShareDelta(new BigDecimal("-3"));
        duplicate.setFractionalQty(new BigDecimal("0.500000"));

        assertThatThrownBy(() -> applicationRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
