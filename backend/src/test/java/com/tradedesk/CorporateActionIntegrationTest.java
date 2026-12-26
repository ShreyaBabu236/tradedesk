package com.tradedesk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tradedesk.domain.Account;
import com.tradedesk.domain.CashLedgerEntry;
import com.tradedesk.domain.CorporateAction;
import com.tradedesk.domain.CorporateActionApplication;
import com.tradedesk.domain.Enums.*;
import com.tradedesk.domain.Holding;
import com.tradedesk.domain.Security;
import com.tradedesk.repo.*;
import com.tradedesk.service.BusinessException;
import com.tradedesk.service.CorporateActionService;
import com.tradedesk.service.TradeService;
import com.tradedesk.web.Dtos.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CorporateActionIntegrationTest {

    @Autowired private CorporateActionService corporateActionService;
    @Autowired private TradeService tradeService;
    @Autowired private CorporateActionRepository actionRepository;
    @Autowired private CorporateActionApplicationRepository applicationRepository;
    @Autowired private CashLedgerRepository cashLedgerRepository;
    @Autowired private HoldingRepository holdingRepository;
    @Autowired private AccountRepository accountRepository;
    @Autowired private SecurityRepository securityRepository;

    @Test
    void rejectsCouponActionType() {
        assertThatThrownBy(() -> corporateActionService.createAction(new CreateCorporateActionRequest(
                "CA-COUPON-1", "TLT", "COUPON",
                LocalDate.of(2026, 12, 28), LocalDate.of(2026, 12, 29), LocalDate.of(2026, 12, 30),
                new BigDecimal("1.25"), null, null, null, "Should fail"
        )))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Unsupported action_type");
    }

    @Test
    void recordDateEligibilityUsesSettledTradeHistoryNotCurrentHoldingQty() {
        // ACC-1001 holds 250 AAPL settled as of 2026-12-23; ACC-1002 holds 5 AAPL settled 2026-12-21
        Account acc1 = accountRepository.findByAccountCodeIgnoreCase("ACC-1001").orElseThrow();
        Security aapl = securityRepository.findBySymbolIgnoreCase("AAPL").orElseThrow();

        // Book & settle a later trade on 2026-12-24 (settles 2026-12-25, AFTER record_date 2026-12-23)
        TradeDto laterBuy = tradeService.bookTrade(new BookTradeRequest(
                "TRD-AFTER-REC", "ACC-1001", "AAPL", "BUY",
                new BigDecimal("50.0000"), new BigDecimal("242.000000"), BigDecimal.ZERO,
                "Goldman Sachs", LocalDate.of(2026, 12, 24), LocalDate.of(2026, 12, 25), "After record date"
        ));
        tradeService.settleTrade(laterBuy.id());

        // Sanity check: current holding is now 300, NOT 250
        Holding h = holdingRepository.findByAccountIdAndSecurityId(acc1.getId(), aapl.getId()).orElseThrow();
        assertThat(h.getSettledQty()).isEqualByComparingTo("300.0000");

        // Also deliberately tamper holding settled_qty to 999 to prove preview ignores it
        h.setSettledQty(new BigDecimal("999.0000"));
        holdingRepository.saveAndFlush(h);

        CorporateAction div = actionRepository.findAll().stream()
                .filter(a -> a.getActionRef().equals("CA-2026-001")).findFirst().orElseThrow();

        CorporateActionPreviewDto preview = corporateActionService.preview(div.getId(), null);
        assertThat(preview.canApply()).isTrue();
        CorporateActionPreviewLineDto acc1Line = preview.lines().stream()
                .filter(l -> l.accountCode().equals("ACC-1001")).findFirst().orElseThrow();
        assertThat(acc1Line.eligibleQty()).isEqualByComparingTo("250.0000");
        assertThat(acc1Line.dividendCashAmount()).isEqualByComparingTo("125.00");

        // Record date 2026-12-20: ACC-1001 bought 200 (settle 12-16) + 100 (settle 12-18) = 300 (before 12-22 sell of 50);
        // ACC-1002 bought 5 on 12-18 settling 12-21 -> NOT eligible on 2026-12-20!
        CorporateActionDto earlierDiv = corporateActionService.createAction(new CreateCorporateActionRequest(
                "CA-HIST-CHECK", "AAPL", "DIVIDEND",
                LocalDate.of(2026, 12, 19), LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 24),
                new BigDecimal("1.000000"), null, null, null, "Historical eligibility test"
        ));
        CorporateActionPreviewDto earlierPreview = corporateActionService.preview(earlierDiv.id(), null);
        assertThat(earlierPreview.lines()).hasSize(1);
        assertThat(earlierPreview.lines().getFirst().accountCode()).isEqualTo("ACC-1001");
        assertThat(earlierPreview.lines().getFirst().eligibleQty()).isEqualByComparingTo("300.0000");
    }

    @Test
    void reverseSplitOneForTwoOnFiveSharesRequiresCashInLieuAndPaysHalfShareCash() {
        // CA-2026-002: AAPL 1-for-2 reverse split, cash_in_lieu_price = NULL
        // ACC-1001: 250 -> 125 (delta -125, frac 0)
        // ACC-1002:   5 ->   2 (delta  -3, frac 0.5)
        CorporateAction revSplit = actionRepository.findAll().stream()
                .filter(a -> a.getActionRef().equals("CA-2026-002")).findFirst().orElseThrow();

        // Preview without cash_in_lieu_price must flag required & block apply (never defaults to last_price!)
        CorporateActionPreviewDto blockedPreview = corporateActionService.preview(revSplit.getId(), null);
        assertThat(blockedPreview.hasFractions()).isTrue();
        assertThat(blockedPreview.requiresCashInLieuPrice()).isTrue();
        assertThat(blockedPreview.canApply()).isFalse();
        assertThat(blockedPreview.applyBlockedReason()).contains("cash_in_lieu_price");

        assertThatThrownBy(() -> corporateActionService.apply(revSplit.getId(), null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("cash_in_lieu_price");

        // Preview with explicit cash_in_lieu_price = 480.00 -> 0.5 * 480 = $240.00
        BigDecimal cilPrice = new BigDecimal("480.000000");
        CorporateActionPreviewDto readyPreview = corporateActionService.preview(revSplit.getId(), cilPrice);
        assertThat(readyPreview.canApply()).isTrue();

        CorporateActionPreviewLineDto acc2Preview = readyPreview.lines().stream()
                .filter(l -> l.accountCode().equals("ACC-1002")).findFirst().orElseThrow();
        assertThat(acc2Preview.eligibleQty()).isEqualByComparingTo("5.0000");
        assertThat(acc2Preview.newTotalRaw()).isEqualByComparingTo("2.500000");
        assertThat(acc2Preview.roundedTotalQty()).isEqualByComparingTo("2");
        assertThat(acc2Preview.wholeShareDelta()).isEqualByComparingTo("-3");
        assertThat(acc2Preview.fractionalQty()).isEqualByComparingTo("0.500000");
        assertThat(acc2Preview.fractionalCashAmount()).isEqualByComparingTo("240.00");
        assertThat(acc2Preview.prevAvgCost()).isEqualByComparingTo("230.000000");
        assertThat(acc2Preview.newAvgCost()).isEqualByComparingTo("460.000000");

        // Preview did not mutate DB
        assertThat(applicationRepository.findByCorporateActionIdOrderByIdAsc(revSplit.getId())).isEmpty();

        Account acc2 = accountRepository.findByAccountCodeIgnoreCase("ACC-1002").orElseThrow();
        Security aapl = securityRepository.findBySymbolIgnoreCase("AAPL").orElseThrow();
        BigDecimal cashBefore = cashLedgerRepository.sumBalanceByAccountId(acc2.getId());

        // Apply
        CorporateActionApplyResultDto applied = corporateActionService.apply(
                revSplit.getId(), new ApplyCorporateActionRequest(cilPrice));
        assertThat(applied.action().status()).isEqualTo(CorporateActionStatus.APPLIED);

        Holding h2 = holdingRepository.findByAccountIdAndSecurityId(acc2.getId(), aapl.getId()).orElseThrow();
        assertThat(h2.getSettledQty()).isEqualByComparingTo("2.0000");
        assertThat(h2.getAvgCost()).isEqualByComparingTo("460.000000");

        BigDecimal cashAfter = cashLedgerRepository.sumBalanceByAccountId(acc2.getId());
        assertThat(cashAfter).isEqualByComparingTo(cashBefore.add(new BigDecimal("240.00")));

        // Cannot apply twice
        assertThatThrownBy(() -> corporateActionService.apply(
                revSplit.getId(), new ApplyCorporateActionRequest(cilPrice)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("ANNOUNCED");

        // Reverse cleanly via offsetting entries
        CorporateActionReversePreviewDto revPreview = corporateActionService.previewReverse(revSplit.getId());
        assertThat(revPreview.canReverse()).isTrue();
        assertThat(revPreview.totalCashReversal()).isEqualByComparingTo("-240.00");
        assertThat(revPreview.totalShareDeltaReversal()).isEqualByComparingTo("128"); // 125 + 3

        CorporateActionApplyResultDto reversed = corporateActionService.reverse(revSplit.getId());
        assertThat(reversed.action().status()).isEqualTo(CorporateActionStatus.REVERSED);

        // Holding & cash fully restored
        Holding h2Restored = holdingRepository.findByAccountIdAndSecurityId(acc2.getId(), aapl.getId()).orElseThrow();
        assertThat(h2Restored.getSettledQty()).isEqualByComparingTo("5.0000");
        assertThat(h2Restored.getAvgCost()).isEqualByComparingTo("230.000000");
        assertThat(cashLedgerRepository.sumBalanceByAccountId(acc2.getId())).isEqualByComparingTo(cashBefore);

        // Original APPLY rows and original FRACTIONAL_CASH row were NOT deleted or mutated
        List<CorporateActionApplication> allApps = applicationRepository.findByCorporateActionIdOrderByIdAsc(revSplit.getId());
        assertThat(allApps).hasSize(4); // 2 APPLY + 2 REVERSAL
        assertThat(allApps.stream().filter(a -> a.getEntryKind() == ApplicationEntryKind.REVERSAL))
                .allMatch(a -> a.getReversalOf() != null);

        List<CashLedgerEntry> caCash = cashLedgerRepository
                .findByReferenceTypeAndReferenceIdAndAccountIdAndEntryTypeInOrderByIdAsc(
                        ReferenceType.CORPORATE_ACTION, revSplit.getId(), acc2.getId(),
                        List.of(CashEntryType.FRACTIONAL_CASH, CashEntryType.CA_REVERSAL));
        assertThat(caCash).hasSize(2);
        assertThat(caCash.get(0).getEntryType()).isEqualTo(CashEntryType.FRACTIONAL_CASH);
        assertThat(caCash.get(0).getAmount()).isEqualByComparingTo("240.00");
        assertThat(caCash.get(1).getEntryType()).isEqualTo(CashEntryType.CA_REVERSAL);
        assertThat(caCash.get(1).getAmount()).isEqualByComparingTo("-240.00");
        assertThat(caCash.get(1).getReversalOf().getId()).isEqualTo(caCash.get(0).getId());

        // Double reversal blocked
        assertThatThrownBy(() -> corporateActionService.reverse(revSplit.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Only APPLIED");
    }

    @Test
    void bonusIssueWholeAndFractionalWithExactBigDecimalMath() {
        // CA-2026-003: JPM 1-for-5 bonus on 120 shares -> +24 whole, 0 fractional, no CIL price needed
        CorporateAction jpmBonus = actionRepository.findAll().stream()
                .filter(a -> a.getActionRef().equals("CA-2026-003")).findFirst().orElseThrow();
        CorporateActionPreviewDto jpmPreview = corporateActionService.preview(jpmBonus.getId(), null);
        assertThat(jpmPreview.hasFractions()).isFalse();
        assertThat(jpmPreview.canApply()).isTrue();
        assertThat(jpmPreview.totalWholeShareDelta()).isEqualByComparingTo("24");
        corporateActionService.apply(jpmBonus.getId(), null);

        Account acc3 = accountRepository.findByAccountCodeIgnoreCase("ACC-1003").orElseThrow();
        Security jpm = securityRepository.findBySymbolIgnoreCase("JPM").orElseThrow();
        Holding hJpm = holdingRepository.findByAccountIdAndSecurityId(acc3.getId(), jpm.getId()).orElseThrow();
        assertThat(hJpm.getSettledQty()).isEqualByComparingTo("144.0000");
        assertThat(hJpm.getAvgCost()).isEqualByComparingTo("201.041667"); // 241.25 * 5 / 6

        // CA-2026-004: SPY 1-for-7 bonus on 60 shares -> 480/7 = 68 rem 4 -> +8 whole, frac 0.571429, cash = 4 * 595.40 / 7 = 340.23
        CorporateAction spyBonus = actionRepository.findAll().stream()
                .filter(a -> a.getActionRef().equals("CA-2026-004")).findFirst().orElseThrow();
        CorporateActionPreviewDto spyPreview = corporateActionService.preview(spyBonus.getId(), null);
        assertThat(spyPreview.canApply()).isTrue();
        assertThat(spyPreview.totalWholeShareDelta()).isEqualByComparingTo("8");
        assertThat(spyPreview.totalFractionalQty()).isEqualByComparingTo("0.571429");
        assertThat(spyPreview.totalFractionalCash()).isEqualByComparingTo("340.23");
        corporateActionService.apply(spyBonus.getId(), null);

        Security spy = securityRepository.findBySymbolIgnoreCase("SPY").orElseThrow();
        Holding hSpy = holdingRepository.findByAccountIdAndSecurityId(acc3.getId(), spy.getId()).orElseThrow();
        assertThat(hSpy.getSettledQty()).isEqualByComparingTo("68.0000");
    }

    @Test
    void reversalBlockedByLaterTradeOrLaterCorporateActionOnSameHolding() throws InterruptedException {
        // Apply CA-2026-001 (AAPL dividend, record 2026-12-23)
        CorporateAction div = actionRepository.findAll().stream()
                .filter(a -> a.getActionRef().equals("CA-2026-001")).findFirst().orElseThrow();
        corporateActionService.apply(div.getId(), null);

        // Wait a tick so later action/trade timestamps are strictly after appliedAt
        Thread.sleep(25);

        // Apply a later corporate action on AAPL (CA-2026-002 reverse split, record 2026-12-29)
        CorporateAction revSplit = actionRepository.findAll().stream()
                .filter(a -> a.getActionRef().equals("CA-2026-002")).findFirst().orElseThrow();
        corporateActionService.apply(revSplit.getId(), new ApplyCorporateActionRequest(new BigDecimal("480.00")));

        // Reversing CA-2026-001 must be BLOCKED because CA-2026-002 is applied after it
        CorporateActionReversePreviewDto blockedByCa = corporateActionService.previewReverse(div.getId());
        assertThat(blockedByCa.canReverse()).isFalse();
        assertThat(blockedByCa.blockingReasons()).anyMatch(r -> r.contains("CA-2026-002"));
        assertThatThrownBy(() -> corporateActionService.reverse(div.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("CA-2026-002");

        // Now reverse CA-2026-002 first -> unblocks CA-2026-001!
        corporateActionService.reverse(revSplit.getId());
        assertThat(corporateActionService.previewReverse(div.getId()).canReverse()).isTrue();

        // Now book a later trade on ACC-1001 / AAPL -> blocks reversing CA-2026-001 again!
        Thread.sleep(25);
        tradeService.bookTrade(new BookTradeRequest(
                "TRD-BLOCK-REV-1", "ACC-1001", "AAPL", "BUY",
                new BigDecimal("10.0000"), new BigDecimal("242.500000"), BigDecimal.ZERO,
                "Goldman Sachs", LocalDate.of(2026, 12, 24), null, "Later trade blocks reversal"
        ));

        CorporateActionReversePreviewDto blockedByTrade = corporateActionService.previewReverse(div.getId());
        assertThat(blockedByTrade.canReverse()).isFalse();
        assertThat(blockedByTrade.blockingReasons()).anyMatch(r -> r.contains("TRD-BLOCK-REV-1"));
        assertThatThrownBy(() -> corporateActionService.reverse(div.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("TRD-BLOCK-REV-1");
    }
}
