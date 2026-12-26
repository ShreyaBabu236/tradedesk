package com.tradedesk.service;

import com.tradedesk.domain.*;
import com.tradedesk.domain.Enums.*;
import com.tradedesk.repo.*;
import com.tradedesk.web.Dtos.*;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ReconciliationService {

    private static final List<BreakStatus> ACTIVE_BREAK_STATUSES = List.of(BreakStatus.OPEN, BreakStatus.INVESTIGATING);
    private static final List<String> REQUIRED_HEADERS = List.of(
            "trade_ref", "account_code", "symbol", "side", "quantity", "price", "trade_date"
    );

    private final TradeRepository tradeRepository;
    private final AccountRepository accountRepository;
    private final SecurityRepository securityRepository;
    private final ReconBreakRepository breakRepository;

    public ReconciliationService(
            TradeRepository tradeRepository,
            AccountRepository accountRepository,
            SecurityRepository securityRepository,
            ReconBreakRepository breakRepository
    ) {
        this.tradeRepository = tradeRepository;
        this.accountRepository = accountRepository;
        this.securityRepository = securityRepository;
        this.breakRepository = breakRepository;
    }

    @Transactional(readOnly = true)
    public List<BreakDto> listBreaks(String status, String breakType) {
        return breakRepository.findAllByOrderByDetectedDateDescIdDesc().stream()
                .filter(b -> status == null || status.isBlank() || b.getStatus().name().equalsIgnoreCase(status.trim()))
                .filter(b -> breakType == null || breakType.isBlank() || b.getBreakType().name().equalsIgnoreCase(breakType.trim()))
                .map(DtoMapper::toBreakDto)
                .toList();
    }

    @Transactional
    public BreakDto updateBreak(Long id, UpdateBreakRequest req) {
        ReconBreak b = breakRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Break not found: " + id));
        if (req == null || req.status() == null) {
            throw new BusinessException("VALIDATION_ERROR", "status is required.");
        }
        b.setStatus(req.status());
        if (req.resolutionNotes() != null) {
            String notes = req.resolutionNotes().trim();
            b.setResolutionNotes(notes.length() > 500 ? notes.substring(0, 500) : notes);
        }
        if (req.status() == BreakStatus.RESOLVED || req.status() == BreakStatus.WAIVED) {
            b.setResolvedAt(Instant.now());
        } else {
            b.setResolvedAt(null);
        }
        return DtoMapper.toBreakDto(breakRepository.save(b));
    }

    @Transactional
    public ReconciliationResult reconcileBrokerCsv(MultipartFile file, LocalDate detectedDateParam) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("EMPTY_FILE", "Broker CSV file is required and cannot be empty.");
        }

        LocalDate detectedDate = detectedDateParam != null ? detectedDateParam : LocalDate.now();
        List<BrokerRow> brokerRows = parseBrokerCsv(file);
        if (brokerRows.isEmpty()) {
            throw new BusinessException("EMPTY_FILE", "Broker CSV contains no trade rows.");
        }

        LocalDate scopeStart = brokerRows.stream().map(BrokerRow::tradeDate).min(LocalDate::compareTo).orElse(detectedDate);
        LocalDate scopeEnd = brokerRows.stream().map(BrokerRow::tradeDate).max(LocalDate::compareTo).orElse(detectedDate);

        Set<String> brokerRefs = new HashSet<>();
        int matchedCount = 0;
        int createdCount = 0;
        int updatedCount = 0;
        List<BreakDto> resultBreaks = new ArrayList<>();

        for (BrokerRow row : brokerRows) {
            String ref = row.tradeRef().toUpperCase(Locale.ROOT);
            brokerRefs.add(ref);

            Optional<Trade> internalOpt = tradeRepository.findByTradeRefIgnoreCase(ref)
                    .filter(t -> t.getStatus() != TradeStatus.CANCELLED);

            if (internalOpt.isEmpty()) {
                Account acc = accountRepository.findByAccountCodeIgnoreCase(row.accountCode()).orElse(null);
                Security sec = securityRepository.findBySymbolIgnoreCase(row.symbol()).orElse(null);
                UpsertOutcome outcome = upsertBreak(
                        BreakType.MISSING_INTERNAL, BreakSeverity.HIGH, ref,
                        acc, sec, null,
                        BigDecimal.ZERO, row.quantity(), row.quantity().negate(),
                        detectedDate,
                        "Present in broker CSV (" + row.side() + " " + fmt(row.quantity()) + " " + row.symbol()
                                + " @ " + fmt(row.price()) + ") but missing in TradeDesk."
                );
                if (outcome.created()) createdCount++; else updatedCount++;
                resultBreaks.add(DtoMapper.toBreakDto(outcome.reconBreak()));
                continue;
            }

            Trade internal = internalOpt.get();
            boolean anyMismatch = false;

            if (internal.getQuantity().compareTo(row.quantity()) != 0) {
                anyMismatch = true;
                BigDecimal diff = internal.getQuantity().subtract(row.quantity());
                UpsertOutcome outcome = upsertBreak(
                        BreakType.QUANTITY_MISMATCH, BreakSeverity.HIGH, ref,
                        internal.getAccount(), internal.getSecurity(), internal,
                        internal.getQuantity(), row.quantity(), diff,
                        detectedDate,
                        "Quantity mismatch: internal=" + fmt(internal.getQuantity()) + ", broker=" + fmt(row.quantity())
                );
                if (outcome.created()) createdCount++; else updatedCount++;
                resultBreaks.add(DtoMapper.toBreakDto(outcome.reconBreak()));
            }

            if (internal.getPrice().compareTo(row.price()) != 0) {
                anyMismatch = true;
                BigDecimal diff = internal.getPrice().subtract(row.price());
                UpsertOutcome outcome = upsertBreak(
                        BreakType.PRICE_MISMATCH, BreakSeverity.HIGH, ref,
                        internal.getAccount(), internal.getSecurity(), internal,
                        internal.getPrice(), row.price(), diff,
                        detectedDate,
                        "Price mismatch: internal=" + fmt(internal.getPrice()) + ", broker=" + fmt(row.price())
                );
                if (outcome.created()) createdCount++; else updatedCount++;
                resultBreaks.add(DtoMapper.toBreakDto(outcome.reconBreak()));
            }

            List<String> attrDiffs = new ArrayList<>();
            if (!internal.getAccount().getAccountCode().equalsIgnoreCase(row.accountCode())) {
                attrDiffs.add("account internal=" + internal.getAccount().getAccountCode() + " vs broker=" + row.accountCode());
            }
            if (!internal.getSecurity().getSymbol().equalsIgnoreCase(row.symbol())) {
                attrDiffs.add("symbol internal=" + internal.getSecurity().getSymbol() + " vs broker=" + row.symbol());
            }
            if (internal.getSide() != row.side()) {
                attrDiffs.add("side internal=" + internal.getSide() + " vs broker=" + row.side());
            }
            if (!attrDiffs.isEmpty()) {
                anyMismatch = true;
                UpsertOutcome outcome = upsertBreak(
                        BreakType.TRADE_MISMATCH, BreakSeverity.HIGH, ref,
                        internal.getAccount(), internal.getSecurity(), internal,
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                        detectedDate,
                        "Trade attribute mismatch: " + String.join("; ", attrDiffs)
                );
                if (outcome.created()) createdCount++; else updatedCount++;
                resultBreaks.add(DtoMapper.toBreakDto(outcome.reconBreak()));
            }

            if (!anyMismatch) {
                matchedCount++;
            }
        }

        // Flag internal non-cancelled trades within the broker CSV trade-date range missing from broker CSV
        List<Trade> internalInScope = tradeRepository.findByTradeDateBetweenAndStatusNot(
                scopeStart, scopeEnd, TradeStatus.CANCELLED);
        for (Trade internal : internalInScope) {
            String ref = internal.getTradeRef().toUpperCase(Locale.ROOT);
            if (!brokerRefs.contains(ref)) {
                UpsertOutcome outcome = upsertBreak(
                        BreakType.MISSING_BROKER, BreakSeverity.HIGH, ref,
                        internal.getAccount(), internal.getSecurity(), internal,
                        internal.getQuantity(), BigDecimal.ZERO, internal.getQuantity(),
                        detectedDate,
                        "Booked in TradeDesk (" + internal.getSide() + " " + fmt(internal.getQuantity()) + " "
                                + internal.getSecurity().getSymbol() + " @ " + fmt(internal.getPrice())
                                + ") on " + internal.getTradeDate() + " but missing from broker CSV."
                );
                if (outcome.created()) createdCount++; else updatedCount++;
                resultBreaks.add(DtoMapper.toBreakDto(outcome.reconBreak()));
            }
        }

        return new ReconciliationResult(
                detectedDate, scopeStart, scopeEnd,
                brokerRows.size(), matchedCount, createdCount, updatedCount, resultBreaks
        );
    }

    private UpsertOutcome upsertBreak(
            BreakType type, BreakSeverity severity, String tradeRef,
            Account account, Security security, Trade trade,
            BigDecimal internalVal, BigDecimal externalVal, BigDecimal diff,
            LocalDate detectedDate, String description
    ) {
        Optional<ReconBreak> existingOpt = breakRepository
                .findFirstByTradeRefAndBreakTypeAndStatusIn(tradeRef, type, ACTIVE_BREAK_STATUSES);

        if (existingOpt.isPresent()) {
            ReconBreak existing = existingOpt.get();
            existing.setInternalValue(scale6(internalVal));
            existing.setExternalValue(scale6(externalVal));
            existing.setDifference(scale6(diff));
            existing.setDetectedDate(detectedDate);
            existing.setDescription(trimDesc(description));
            return new UpsertOutcome(false, breakRepository.save(existing));
        }

        ReconBreak b = new ReconBreak();
        b.setBreakRef("BRK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        b.setBreakType(type);
        b.setSeverity(severity);
        b.setStatus(BreakStatus.OPEN);
        b.setTradeRef(tradeRef);
        b.setAccount(account);
        b.setSecurity(security);
        b.setTrade(trade);
        b.setInternalValue(scale6(internalVal));
        b.setExternalValue(scale6(externalVal));
        b.setDifference(scale6(diff));
        b.setDetectedDate(detectedDate);
        b.setDescription(trimDesc(description));
        return new UpsertOutcome(true, breakRepository.save(b));
    }

    private List<BrokerRow> parseBrokerCsv(MultipartFile file) {
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setIgnoreEmptyLines(true)
                .setTrim(true)
                .build();

        List<BrokerRow> rows = new ArrayList<>();
        Set<String> seenRefs = new HashSet<>();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8));
             CSVParser parser = format.parse(reader)) {

            Map<String, Integer> headerMap = TradeService.normalizeHeaders(parser.getHeaderMap());
            List<String> missing = REQUIRED_HEADERS.stream().filter(h -> !headerMap.containsKey(h)).toList();
            if (!missing.isEmpty()) {
                throw new BusinessException("MISSING_HEADERS",
                        "Missing required broker CSV headers: " + String.join(", ", missing));
            }

            for (CSVRecord record : parser) {
                int rowNum = (int) record.getRecordNumber();
                try {
                    String ref = TradeService.requireText(TradeService.getCsvField(record, headerMap, "trade_ref"), "trade_ref", 32)
                            .toUpperCase(Locale.ROOT);
                    if (!seenRefs.add(ref)) {
                        throw new BusinessException("DUPLICATE_TRADE_REF",
                                "Duplicate trade_ref in broker CSV: " + ref);
                    }
                    String accountCode = TradeService.requireText(TradeService.getCsvField(record, headerMap, "account_code"), "account_code", 32);
                    String symbol = TradeService.requireText(TradeService.getCsvField(record, headerMap, "symbol"), "symbol", 20);
                    TradeSide side = TradeService.parseSide(TradeService.getCsvField(record, headerMap, "side"));
                    BigDecimal qty = TradeService.validateDecimal(
                            TradeService.parseBigDecimal(TradeService.getCsvField(record, headerMap, "quantity"), "quantity"),
                            "quantity", 4, true, false);
                    BigDecimal price = TradeService.validateDecimal(
                            TradeService.parseBigDecimal(TradeService.getCsvField(record, headerMap, "price"), "price"),
                            "price", 6, false, true);
                    LocalDate tradeDate = TradeService.parseDate(
                            TradeService.getCsvField(record, headerMap, "trade_date"), "trade_date", true);
                    LocalDate settleDate = TradeService.parseDate(
                            TradeService.getCsvField(record, headerMap, "settlement_date"), "settlement_date", false);
                    rows.add(new BrokerRow(ref, accountCode, symbol, side, qty, price, tradeDate, settleDate));
                } catch (BusinessException ex) {
                    throw new BusinessException(ex.getCode(), "Broker CSV row " + rowNum + ": " + ex.getMessage());
                }
            }
        } catch (IOException ex) {
            throw new BusinessException("CSV_READ_ERROR", "Unable to read broker CSV: " + ex.getMessage());
        }
        return rows;
    }

    private static BigDecimal scale6(BigDecimal v) {
        return v == null ? BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP) : v.setScale(6, RoundingMode.HALF_UP);
    }

    private static String fmt(BigDecimal v) {
        return v == null ? "0" : v.stripTrailingZeros().toPlainString();
    }

    private static String trimDesc(String s) {
        return s.length() > 255 ? s.substring(0, 255) : s;
    }

    private record BrokerRow(
            String tradeRef, String accountCode, String symbol, TradeSide side,
            BigDecimal quantity, BigDecimal price, LocalDate tradeDate, LocalDate settlementDate
    ) {}

    private record UpsertOutcome(boolean created, ReconBreak reconBreak) {}
}
