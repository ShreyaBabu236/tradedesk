package com.tradedesk.service;

import com.tradedesk.domain.*;
import com.tradedesk.domain.Enums.*;
import com.tradedesk.repo.*;
import com.tradedesk.web.Dtos.*;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CorporateActionService {

    private static final BigDecimal ZERO_QTY = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
    private static final BigDecimal ZERO_WHOLE = BigDecimal.ZERO.setScale(0, RoundingMode.HALF_UP);
    private static final BigDecimal ZERO_FRAC = BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
    private static final BigDecimal ZERO_PRICE = BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
    private static final BigDecimal ZERO_CASH = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final List<CashEntryType> CA_PAYOUT_TYPES = List.of(CashEntryType.DIVIDEND, CashEntryType.FRACTIONAL_CASH);

    private final CorporateActionRepository actionRepository;
    private final CorporateActionApplicationRepository applicationRepository;
    private final AccountRepository accountRepository;
    private final SecurityRepository securityRepository;
    private final TradeRepository tradeRepository;
    private final HoldingRepository holdingRepository;
    private final CashLedgerRepository cashLedgerRepository;

    public CorporateActionService(
            CorporateActionRepository actionRepository,
            CorporateActionApplicationRepository applicationRepository,
            AccountRepository accountRepository,
            SecurityRepository securityRepository,
            TradeRepository tradeRepository,
            HoldingRepository holdingRepository,
            CashLedgerRepository cashLedgerRepository
    ) {
        this.actionRepository = actionRepository;
        this.applicationRepository = applicationRepository;
        this.accountRepository = accountRepository;
        this.securityRepository = securityRepository;
        this.tradeRepository = tradeRepository;
        this.holdingRepository = holdingRepository;
        this.cashLedgerRepository = cashLedgerRepository;
    }

    @Transactional(readOnly = true)
    public List<CorporateActionDto> listActions() {
        return actionRepository.findAllByOrderByRecordDateDescIdDesc().stream()
                .map(DtoMapper::toCorporateActionDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public CorporateActionDto getAction(Long id) {
        return DtoMapper.toCorporateActionDto(findActionOrThrow(id));
    }

    @Transactional(readOnly = true)
    public List<CorporateActionApplicationDto> listApplications(Long actionId) {
        findActionOrThrow(actionId);
        return applicationRepository.findByCorporateActionIdOrderByIdAsc(actionId).stream()
                .map(DtoMapper::toCorporateActionApplicationDto)
                .toList();
    }

    @Transactional
    public CorporateActionDto createAction(CreateCorporateActionRequest req) {
        if (req == null) {
            throw new BusinessException("INVALID_REQUEST", "Corporate action payload is required.");
        }
        String actionRef = TradeService.requireText(req.actionRef(), "action_ref", 32).toUpperCase(Locale.ROOT);
        if (actionRepository.existsByActionRefIgnoreCase(actionRef)) {
            throw new BusinessException("DUPLICATE_ACTION_REF", "Corporate action ref already exists: " + actionRef);
        }

        String symbol = TradeService.requireText(req.symbol(), "symbol", 20);
        Security security = securityRepository.findBySymbolIgnoreCase(symbol)
                .orElseThrow(() -> new BusinessException("SECURITY_NOT_FOUND", "Security not found: " + symbol));

        CorporateActionType actionType = parseActionType(req.actionType());

        if (req.exDate() == null || req.recordDate() == null || req.payDate() == null) {
            throw new BusinessException("VALIDATION_ERROR", "ex_date, record_date, and pay_date are required.");
        }

        BigDecimal cashRate = null;
        BigDecimal ratioNum = null;
        BigDecimal ratioDen = null;
        BigDecimal cashInLieuPrice = null;

        if (req.cashInLieuPrice() != null) {
            cashInLieuPrice = TradeService.validateDecimal(req.cashInLieuPrice(), "cash_in_lieu_price", 6, true, false);
        }

        if (actionType == CorporateActionType.DIVIDEND) {
            cashRate = TradeService.validateDecimal(req.cashRate(), "cash_rate", 6, true, false);
            if (req.ratioNumerator() != null || req.ratioDenominator() != null) {
                throw new BusinessException("VALIDATION_ERROR", "DIVIDEND must not specify split/bonus ratio.");
            }
            cashInLieuPrice = null;
        } else {
            ratioNum = TradeService.validateDecimal(req.ratioNumerator(), "ratio_numerator", 4, true, false);
            ratioDen = TradeService.validateDecimal(req.ratioDenominator(), "ratio_denominator", 4, true, false);
        }

        CorporateAction ca = new CorporateAction();
        ca.setActionRef(actionRef);
        ca.setSecurity(security);
        ca.setActionType(actionType);
        ca.setExDate(req.exDate());
        ca.setRecordDate(req.recordDate());
        ca.setPayDate(req.payDate());
        ca.setCashRate(cashRate);
        ca.setRatioNumerator(ratioNum);
        ca.setRatioDenominator(ratioDen);
        ca.setCashInLieuPrice(cashInLieuPrice);
        ca.setStatus(CorporateActionStatus.ANNOUNCED);
        if (req.description() != null && !req.description().isBlank()) {
            String desc = req.description().trim();
            ca.setDescription(desc.length() > 255 ? desc.substring(0, 255) : desc);
        }
        return DtoMapper.toCorporateActionDto(actionRepository.save(ca));
    }

    @Transactional(readOnly = true)
    public CorporateActionPreviewDto preview(Long id, BigDecimal overrideCashInLieuPrice) {
        CorporateAction ca = findActionOrThrow(id);
        BigDecimal validatedOverride = overrideCashInLieuPrice != null
                ? TradeService.validateDecimal(overrideCashInLieuPrice, "cash_in_lieu_price", 6, true, false)
                : null;
        return buildPreview(ca, validatedOverride);
    }

    @Transactional
    public CorporateActionApplyResultDto apply(Long id, ApplyCorporateActionRequest req) {
        CorporateAction ca = findActionOrThrow(id);
        if (ca.getStatus() != CorporateActionStatus.ANNOUNCED) {
            throw new BusinessException("INVALID_STATUS",
                    "Only ANNOUNCED corporate actions can be applied. Current status: " + ca.getStatus());
        }

        BigDecimal overridePrice = (req != null && req.cashInLieuPrice() != null)
                ? TradeService.validateDecimal(req.cashInLieuPrice(), "cash_in_lieu_price", 6, true, false)
                : null;

        CorporateActionPreviewDto preview = buildPreview(ca, overridePrice);

        if (preview.requiresCashInLieuPrice() && preview.effectiveCashInLieuPrice() == null) {
            throw new BusinessException("CASH_IN_LIEU_REQUIRED",
                    "cash_in_lieu_price is required because one or more accounts have fractional shares.");
        }
        if (preview.lines().isEmpty()) {
            throw new BusinessException("NO_ELIGIBLE_HOLDINGS",
                    "No accounts have settled holdings in " + ca.getSecurity().getSymbol()
                            + " as of record date " + ca.getRecordDate() + ".");
        }
        if (!preview.canApply()) {
            throw new BusinessException("CANNOT_APPLY", preview.applyBlockedReason());
        }

        if (preview.hasFractions() && preview.effectiveCashInLieuPrice() != null) {
            ca.setCashInLieuPrice(preview.effectiveCashInLieuPrice());
        }

        final CorporateAction action = ca;
        List<CorporateActionApplicationDto> createdApps = new ArrayList<>();
        for (CorporateActionPreviewLineDto line : preview.lines()) {
            if (applicationRepository.existsByCorporateActionIdAndAccountIdAndEntryKind(
                    action.getId(), line.accountId(), ApplicationEntryKind.APPLY)) {
                throw new BusinessException("ALREADY_APPLIED",
                        "Action " + action.getActionRef() + " was already applied to account " + line.accountCode() + ".");
            }

            Account account = accountRepository.findById(line.accountId())
                    .orElseThrow(() -> new NotFoundException("Account not found: " + line.accountId()));

            Holding holding = holdingRepository
                    .findByAccountIdAndSecurityId(account.getId(), action.getSecurity().getId())
                    .orElseGet(() -> {
                        Holding h = new Holding();
                        h.setAccount(account);
                        h.setSecurity(action.getSecurity());
                        h.setSettledQty(ZERO_QTY);
                        h.setPendingQty(ZERO_QTY);
                        h.setAvgCost(ZERO_PRICE);
                        return h;
                    });

            BigDecimal newSettledQty = holding.getSettledQty().add(line.wholeShareDelta()).setScale(4, RoundingMode.HALF_UP);
            if (newSettledQty.compareTo(BigDecimal.ZERO) < 0) {
                throw new BusinessException("NEGATIVE_HOLDING",
                        "Applying " + ca.getActionRef() + " would make holding negative for "
                                + account.getAccountCode() + " / " + ca.getSecurity().getSymbol() + ".");
            }

            if (line.wholeShareDelta().compareTo(BigDecimal.ZERO) != 0 || ca.getActionType() != CorporateActionType.DIVIDEND) {
                holding.setSettledQty(newSettledQty);
                holding.setAvgCost(line.newAvgCost());
                holding.setUpdatedAt(Instant.now());
                holdingRepository.save(holding);
            }

            CorporateActionApplication app = new CorporateActionApplication();
            app.setCorporateAction(ca);
            app.setAccount(account);
            app.setSecurity(ca.getSecurity());
            app.setEntryKind(ApplicationEntryKind.APPLY);
            app.setEffectiveDate(ca.getRecordDate());
            app.setEligibleQty(line.eligibleQty());
            app.setWholeShareDelta(line.wholeShareDelta());
            app.setFractionalQty(line.fractionalQty());
            app.setCashInLieuPrice(line.fractionalQty().compareTo(BigDecimal.ZERO) > 0 ? line.cashInLieuPrice() : null);
            app.setFractionalCashAmount(line.fractionalCashAmount());
            app.setCashAmount(line.dividendCashAmount());
            app.setPrevAvgCost(line.prevAvgCost());
            app.setNewAvgCost(line.newAvgCost());
            app = applicationRepository.saveAndFlush(app);

            if (line.dividendCashAmount().compareTo(BigDecimal.ZERO) > 0) {
                CashLedgerEntry divEntry = new CashLedgerEntry();
                divEntry.setAccount(account);
                divEntry.setEntryType(CashEntryType.DIVIDEND);
                divEntry.setCurrency(account.getCurrency());
                divEntry.setAmount(line.dividendCashAmount());
                divEntry.setValueDate(ca.getPayDate());
                divEntry.setReferenceType(ReferenceType.CORPORATE_ACTION);
                divEntry.setReferenceId(ca.getId());
                divEntry.setDescription(trimDesc("DIVIDEND " + fmt(line.eligibleQty()) + " " + ca.getSecurity().getSymbol()
                        + " @ " + fmt(ca.getCashRate()) + " (" + ca.getActionRef() + ")"));
                cashLedgerRepository.save(divEntry);
            }

            if (line.fractionalCashAmount().compareTo(BigDecimal.ZERO) > 0) {
                CashLedgerEntry cilEntry = new CashLedgerEntry();
                cilEntry.setAccount(account);
                cilEntry.setEntryType(CashEntryType.FRACTIONAL_CASH);
                cilEntry.setCurrency(account.getCurrency());
                cilEntry.setAmount(line.fractionalCashAmount());
                cilEntry.setValueDate(ca.getPayDate());
                cilEntry.setReferenceType(ReferenceType.CORPORATE_ACTION);
                cilEntry.setReferenceId(ca.getId());
                cilEntry.setDescription(trimDesc("CASH-IN-LIEU " + fmt(line.fractionalQty()) + " "
                        + ca.getSecurity().getSymbol() + " @ " + fmt(line.cashInLieuPrice())
                        + " (" + ca.getActionRef() + ")"));
                cashLedgerRepository.save(cilEntry);
            }

            createdApps.add(DtoMapper.toCorporateActionApplicationDto(app));
        }

        ca.setStatus(CorporateActionStatus.APPLIED);
        ca.setAppliedAt(Instant.now());
        ca = actionRepository.save(ca);

        return new CorporateActionApplyResultDto(DtoMapper.toCorporateActionDto(ca), createdApps);
    }

    @Transactional(readOnly = true)
    public CorporateActionReversePreviewDto previewReverse(Long id) {
        CorporateAction ca = findActionOrThrow(id);
        return buildReversePreview(ca);
    }

    @Transactional
    public CorporateActionApplyResultDto reverse(Long id) {
        CorporateAction ca = findActionOrThrow(id);
        CorporateActionReversePreviewDto revPreview = buildReversePreview(ca);

        if (!revPreview.canReverse()) {
            throw new BusinessException("REVERSAL_BLOCKED",
                    String.join(" | ", revPreview.blockingReasons()));
        }

        List<CorporateActionApplication> applyRows = applicationRepository
                .findByCorporateActionIdAndEntryKindOrderByIdAsc(ca.getId(), ApplicationEntryKind.APPLY);

        List<CorporateActionApplicationDto> reversalDtos = new ArrayList<>();
        for (CorporateActionApplication orig : applyRows) {
            if (applicationRepository.existsByCorporateActionIdAndAccountIdAndEntryKind(
                    ca.getId(), orig.getAccount().getId(), ApplicationEntryKind.REVERSAL)) {
                throw new BusinessException("ALREADY_REVERSED",
                        "Action " + ca.getActionRef() + " was already reversed for account "
                                + orig.getAccount().getAccountCode() + ".");
            }

            Holding holding = holdingRepository
                    .findByAccountIdAndSecurityId(orig.getAccount().getId(), orig.getSecurity().getId())
                    .orElseThrow(() -> new BusinessException("HOLDING_MISSING",
                            "Holding missing for " + orig.getAccount().getAccountCode()
                                    + " / " + orig.getSecurity().getSymbol() + "."));

            BigDecimal restoredQty = holding.getSettledQty().subtract(orig.getWholeShareDelta())
                    .setScale(4, RoundingMode.HALF_UP);
            if (restoredQty.compareTo(BigDecimal.ZERO) < 0) {
                throw new BusinessException("NEGATIVE_HOLDING",
                        "Reversing " + ca.getActionRef() + " would make holding negative for "
                                + orig.getAccount().getAccountCode() + " / " + orig.getSecurity().getSymbol() + ".");
            }

            if (orig.getWholeShareDelta().compareTo(BigDecimal.ZERO) != 0
                    || ca.getActionType() != CorporateActionType.DIVIDEND) {
                holding.setSettledQty(restoredQty);
                holding.setAvgCost(orig.getPrevAvgCost());
                holding.setUpdatedAt(Instant.now());
                holdingRepository.save(holding);
            }

            CorporateActionApplication revApp = new CorporateActionApplication();
            revApp.setCorporateAction(ca);
            revApp.setAccount(orig.getAccount());
            revApp.setSecurity(orig.getSecurity());
            revApp.setEntryKind(ApplicationEntryKind.REVERSAL);
            revApp.setEffectiveDate(orig.getEffectiveDate());
            revApp.setEligibleQty(orig.getEligibleQty());
            revApp.setWholeShareDelta(orig.getWholeShareDelta().negate());
            revApp.setFractionalQty(orig.getFractionalQty());
            revApp.setCashInLieuPrice(orig.getCashInLieuPrice());
            revApp.setFractionalCashAmount(orig.getFractionalCashAmount().negate());
            revApp.setCashAmount(orig.getCashAmount().negate());
            revApp.setPrevAvgCost(orig.getNewAvgCost());
            revApp.setNewAvgCost(orig.getPrevAvgCost());
            revApp.setReversalOf(orig);
            revApp = applicationRepository.saveAndFlush(revApp);

            List<CashLedgerEntry> originalCashEntries = cashLedgerRepository
                    .findByReferenceTypeAndReferenceIdAndAccountIdAndEntryTypeInOrderByIdAsc(
                            ReferenceType.CORPORATE_ACTION, ca.getId(), orig.getAccount().getId(), CA_PAYOUT_TYPES);

            for (CashLedgerEntry origEntry : originalCashEntries) {
                CashLedgerEntry offset = new CashLedgerEntry();
                offset.setAccount(origEntry.getAccount());
                offset.setEntryType(CashEntryType.CA_REVERSAL);
                offset.setCurrency(origEntry.getCurrency());
                offset.setAmount(origEntry.getAmount().negate());
                offset.setValueDate(ca.getPayDate());
                offset.setReferenceType(ReferenceType.CORPORATE_ACTION);
                offset.setReferenceId(ca.getId());
                offset.setReversalOf(origEntry);
                offset.setDescription(trimDesc("REVERSAL of " + origEntry.getDescription()));
                cashLedgerRepository.save(offset);
            }

            reversalDtos.add(DtoMapper.toCorporateActionApplicationDto(revApp));
        }

        ca.setStatus(CorporateActionStatus.REVERSED);
        ca.setReversedAt(Instant.now());
        ca = actionRepository.save(ca);

        return new CorporateActionApplyResultDto(DtoMapper.toCorporateActionDto(ca), reversalDtos);
    }

    private CorporateActionPreviewDto buildPreview(CorporateAction ca, BigDecimal overrideCashInLieuPrice) {
        BigDecimal effectiveCilPrice = overrideCashInLieuPrice != null
                ? overrideCashInLieuPrice
                : ca.getCashInLieuPrice();

        Set<Long> candidateAccountIds = new LinkedHashSet<>();
        candidateAccountIds.addAll(tradeRepository.findDistinctAccountIdsWithSettledTradesAsOf(
                ca.getSecurity().getId(), ca.getRecordDate()));
        candidateAccountIds.addAll(applicationRepository.findDistinctAccountIdsWithPriorApplicationsAsOf(
                ca.getSecurity().getId(), ca.getRecordDate(), ca.getId()));

        List<Account> candidateAccounts = accountRepository.findAllById(candidateAccountIds).stream()
                .sorted(Comparator.comparing(Account::getAccountCode))
                .toList();

        List<CorporateActionPreviewLineDto> lines = new ArrayList<>();
        boolean hasFractions = false;
        boolean anyAlreadyApplied = false;
        boolean anyNegativeProjected = false;

        BigDecimal totalEligible = ZERO_QTY;
        BigDecimal totalWholeDelta = ZERO_WHOLE;
        BigDecimal totalFracQty = ZERO_FRAC;
        BigDecimal totalFracCash = ZERO_CASH;
        BigDecimal totalDivCash = ZERO_CASH;

        for (Account account : candidateAccounts) {
            BigDecimal tradeSettled = tradeRepository
                    .sumSettledQtyAsOf(account.getId(), ca.getSecurity().getId(), ca.getRecordDate())
                    .setScale(4, RoundingMode.HALF_UP);
            BigDecimal priorCaDelta = applicationRepository
                    .sumWholeShareDeltaAsOfExcludingAction(account.getId(), ca.getSecurity().getId(), ca.getRecordDate(), ca.getId())
                    .setScale(4, RoundingMode.HALF_UP);
            BigDecimal eligibleQty = tradeSettled.add(priorCaDelta).setScale(4, RoundingMode.HALF_UP);

            if (eligibleQty.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            Holding holding = holdingRepository
                    .findByAccountIdAndSecurityId(account.getId(), ca.getSecurity().getId())
                    .orElse(null);
            BigDecimal currentSettled = holding != null ? holding.getSettledQty().setScale(4, RoundingMode.HALF_UP) : ZERO_QTY;
            BigDecimal prevAvgCost = holding != null ? holding.getAvgCost().setScale(6, RoundingMode.HALF_UP) : ZERO_PRICE;

            BigDecimal newTotalRaw = eligibleQty;
            BigDecimal roundedTotalQty = eligibleQty.setScale(0, RoundingMode.FLOOR);
            BigDecimal wholeShareDelta = ZERO_WHOLE;
            BigDecimal fractionalQty = ZERO_FRAC;
            BigDecimal fractionalCash = ZERO_CASH;
            BigDecimal dividendCash = ZERO_CASH;
            BigDecimal newAvgCost = prevAvgCost;

            if (ca.getActionType() == CorporateActionType.DIVIDEND) {
                dividendCash = eligibleQty.multiply(ca.getCashRate()).setScale(2, RoundingMode.HALF_UP);
                roundedTotalQty = eligibleQty;
            } else {
                BigDecimal num = ca.getRatioNumerator();
                BigDecimal den = ca.getRatioDenominator();
                // For STOCK_SPLIT (num-for-den): newTotal = eligible * num / den
                // For BONUS_ISSUE (num-for-den): newTotal = eligible * (den + num) / den
                BigDecimal totalFactorNum = ca.getActionType() == CorporateActionType.STOCK_SPLIT
                        ? num
                        : den.add(num);

                BigDecimal numeratorProduct = eligibleQty.multiply(totalFactorNum);
                BigDecimal[] quotAndRem = numeratorProduct.divideAndRemainder(den);
                BigDecimal floorTotal = quotAndRem[0].setScale(0, RoundingMode.UNNECESSARY);
                BigDecimal remainder = quotAndRem[1];

                newTotalRaw = numeratorProduct.divide(den, MathContext.DECIMAL128).setScale(6, RoundingMode.HALF_UP);
                roundedTotalQty = floorTotal;
                wholeShareDelta = floorTotal.subtract(eligibleQty).setScale(0, RoundingMode.HALF_UP);

                if (remainder.compareTo(BigDecimal.ZERO) > 0) {
                    hasFractions = true;
                    fractionalQty = remainder.divide(den, 6, RoundingMode.HALF_UP);
                    if (effectiveCilPrice != null) {
                        fractionalCash = remainder.multiply(effectiveCilPrice)
                                .divide(den, 2, RoundingMode.HALF_UP);
                    }
                }

                BigDecimal projectedSettled = currentSettled.add(wholeShareDelta);
                if (projectedSettled.compareTo(BigDecimal.ZERO) <= 0) {
                    newAvgCost = ZERO_PRICE;
                } else {
                    newAvgCost = prevAvgCost.multiply(den).divide(totalFactorNum, 6, RoundingMode.HALF_UP);
                }
            }

            BigDecimal projectedHolding = currentSettled.add(wholeShareDelta).setScale(4, RoundingMode.HALF_UP);
            if (projectedHolding.compareTo(BigDecimal.ZERO) < 0) {
                anyNegativeProjected = true;
            }

            boolean alreadyApplied = applicationRepository.existsByCorporateActionIdAndAccountIdAndEntryKind(
                    ca.getId(), account.getId(), ApplicationEntryKind.APPLY);
            if (alreadyApplied) {
                anyAlreadyApplied = true;
            }

            BigDecimal lineTotalCash = dividendCash.add(fractionalCash).setScale(2, RoundingMode.HALF_UP);
            lines.add(new CorporateActionPreviewLineDto(
                    account.getId(),
                    account.getAccountCode(),
                    account.getAccountName(),
                    eligibleQty,
                    tradeSettled,
                    priorCaDelta,
                    newTotalRaw,
                    roundedTotalQty,
                    wholeShareDelta,
                    fractionalQty,
                    fractionalQty.compareTo(BigDecimal.ZERO) > 0 ? effectiveCilPrice : null,
                    fractionalCash,
                    dividendCash,
                    lineTotalCash,
                    prevAvgCost,
                    newAvgCost,
                    currentSettled,
                    projectedHolding,
                    alreadyApplied
            ));

            totalEligible = totalEligible.add(eligibleQty);
            totalWholeDelta = totalWholeDelta.add(wholeShareDelta);
            totalFracQty = totalFracQty.add(fractionalQty);
            totalFracCash = totalFracCash.add(fractionalCash);
            totalDivCash = totalDivCash.add(dividendCash);
        }

        boolean requiresCil = hasFractions && effectiveCilPrice == null;
        boolean canApply = true;
        String blockedReason = null;

        if (ca.getStatus() != CorporateActionStatus.ANNOUNCED) {
            canApply = false;
            blockedReason = "Action status is " + ca.getStatus() + "; only ANNOUNCED actions can be applied.";
        } else if (lines.isEmpty()) {
            canApply = false;
            blockedReason = "No accounts have settled holdings as of record date " + ca.getRecordDate() + ".";
        } else if (anyAlreadyApplied) {
            canApply = false;
            blockedReason = "Action has already been applied to one or more eligible accounts.";
        } else if (requiresCil) {
            canApply = false;
            blockedReason = "cash_in_lieu_price is required because one or more accounts have fractional shares (does not default to last_price).";
        } else if (anyNegativeProjected) {
            canApply = false;
            blockedReason = "Applying this action would result in a negative holding quantity.";
        }

        return new CorporateActionPreviewDto(
                DtoMapper.toCorporateActionDto(ca),
                hasFractions,
                requiresCil,
                effectiveCilPrice,
                canApply,
                blockedReason,
                totalEligible.setScale(4, RoundingMode.HALF_UP),
                totalWholeDelta.setScale(0, RoundingMode.HALF_UP),
                totalFracQty.setScale(6, RoundingMode.HALF_UP),
                totalFracCash.setScale(2, RoundingMode.HALF_UP),
                totalDivCash.setScale(2, RoundingMode.HALF_UP),
                totalDivCash.add(totalFracCash).setScale(2, RoundingMode.HALF_UP),
                lines
        );
    }

    private CorporateActionReversePreviewDto buildReversePreview(CorporateAction ca) {
        List<String> blockers = new ArrayList<>();
        List<CorporateActionApplication> applyRows = applicationRepository
                .findByCorporateActionIdAndEntryKindOrderByIdAsc(ca.getId(), ApplicationEntryKind.APPLY);

        if (ca.getStatus() != CorporateActionStatus.APPLIED) {
            blockers.add("Only APPLIED corporate actions can be reversed. Current status: " + ca.getStatus() + ".");
        }
        if (applyRows.isEmpty() && ca.getStatus() == CorporateActionStatus.APPLIED) {
            blockers.add("No APPLY records found for corporate action " + ca.getActionRef() + ".");
        }

        BigDecimal totalShareRev = ZERO_WHOLE;
        BigDecimal totalCashRev = ZERO_CASH;

        for (CorporateActionApplication orig : applyRows) {
            totalShareRev = totalShareRev.add(orig.getWholeShareDelta().negate());
            totalCashRev = totalCashRev.add(orig.getCashAmount().negate()).add(orig.getFractionalCashAmount().negate());

            if (ca.getStatus() != CorporateActionStatus.APPLIED) {
                continue;
            }

            if (ca.getAppliedAt() != null) {
                List<Trade> holdingTrades = tradeRepository
                        .findByAccountIdAndSecurityIdOrderByIdAsc(orig.getAccount().getId(), orig.getSecurity().getId());
                for (Trade t : holdingTrades) {
                    if (t.getStatus() == TradeStatus.CANCELLED || t.getStatus() == TradeStatus.FAILED) {
                        continue;
                    }
                    boolean createdAfter = t.getCreatedAt() != null && t.getCreatedAt().isAfter(ca.getAppliedAt());
                    boolean settledAfter = t.getStatus() == TradeStatus.SETTLED
                            && t.getSettledAt() != null && t.getSettledAt().isAfter(ca.getAppliedAt());
                    if (createdAfter || settledAfter) {
                        blockers.add("Later trade " + t.getTradeRef() + " (" + t.getStatus() + ") exists on "
                                + orig.getAccount().getAccountCode() + " / " + orig.getSecurity().getSymbol() + ".");
                        break;
                    }
                }
            }

            List<CorporateActionApplication> otherActiveApplies = applicationRepository
                    .findOtherActiveAppliesForHolding(orig.getAccount().getId(), orig.getSecurity().getId(), ca.getId());
            for (CorporateActionApplication other : otherActiveApplies) {
                boolean appliedAfter = other.getId() > orig.getId();
                boolean laterRecordDate = other.getCorporateAction().getRecordDate().isAfter(ca.getRecordDate());
                if (appliedAfter || laterRecordDate) {
                    blockers.add("Later corporate action " + other.getCorporateAction().getActionRef()
                            + " (" + other.getCorporateAction().getActionType() + ") exists on "
                            + orig.getAccount().getAccountCode() + " / " + orig.getSecurity().getSymbol() + ".");
                    break;
                }
            }

            Holding holding = holdingRepository
                    .findByAccountIdAndSecurityId(orig.getAccount().getId(), orig.getSecurity().getId())
                    .orElse(null);
            if (holding == null || holding.getSettledQty().subtract(orig.getWholeShareDelta()).compareTo(BigDecimal.ZERO) < 0) {
                blockers.add("Reversing would produce a negative settled holding for "
                        + orig.getAccount().getAccountCode() + " / " + orig.getSecurity().getSymbol() + ".");
            }
        }

        List<CorporateActionApplicationDto> appsDto = applyRows.stream()
                .map(DtoMapper::toCorporateActionApplicationDto)
                .toList();

        return new CorporateActionReversePreviewDto(
                DtoMapper.toCorporateActionDto(ca),
                blockers.isEmpty(),
                blockers,
                totalShareRev.setScale(0, RoundingMode.HALF_UP),
                totalCashRev.setScale(2, RoundingMode.HALF_UP),
                appsDto
        );
    }

    private CorporateAction findActionOrThrow(Long id) {
        return actionRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Corporate action not found: " + id));
    }

    private static CorporateActionType parseActionType(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessException("VALIDATION_ERROR",
                    "action_type is required (DIVIDEND, STOCK_SPLIT, or BONUS_ISSUE).");
        }
        try {
            return CorporateActionType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("VALIDATION_ERROR",
                    "Unsupported action_type '" + raw + "'. Allowed: DIVIDEND, STOCK_SPLIT, BONUS_ISSUE.");
        }
    }

    private static String fmt(BigDecimal v) {
        return v == null ? "0" : v.stripTrailingZeros().toPlainString();
    }

    private static String trimDesc(String s) {
        return s.length() > 255 ? s.substring(0, 255) : s;
    }
}
