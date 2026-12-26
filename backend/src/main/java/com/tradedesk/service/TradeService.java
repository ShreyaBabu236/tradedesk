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
import java.time.format.DateTimeParseException;
import java.util.*;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class TradeService {

    private static final List<TradeStatus> OPEN_STATUSES = List.of(TradeStatus.BOOKED, TradeStatus.MATCHED);
    private static final List<String> REQUIRED_CSV_HEADERS = List.of(
            "trade_ref", "account_code", "symbol", "side", "quantity", "price", "counterparty", "trade_date"
    );

    private final TradeRepository tradeRepository;
    private final AccountRepository accountRepository;
    private final SecurityRepository securityRepository;
    private final HoldingRepository holdingRepository;
    private final CashLedgerRepository cashLedgerRepository;

    public TradeService(
            TradeRepository tradeRepository,
            AccountRepository accountRepository,
            SecurityRepository securityRepository,
            HoldingRepository holdingRepository,
            CashLedgerRepository cashLedgerRepository
    ) {
        this.tradeRepository = tradeRepository;
        this.accountRepository = accountRepository;
        this.securityRepository = securityRepository;
        this.holdingRepository = holdingRepository;
        this.cashLedgerRepository = cashLedgerRepository;
    }

    @Transactional(readOnly = true)
    public List<TradeDto> listTrades(String status, String accountCode, String symbol) {
        return tradeRepository.findAllByOrderByTradeDateDescIdDesc().stream()
                .filter(t -> status == null || status.isBlank() || t.getStatus().name().equalsIgnoreCase(status.trim()))
                .filter(t -> accountCode == null || accountCode.isBlank() || t.getAccount().getAccountCode().equalsIgnoreCase(accountCode.trim()))
                .filter(t -> symbol == null || symbol.isBlank() || t.getSecurity().getSymbol().equalsIgnoreCase(symbol.trim()))
                .map(DtoMapper::toTradeDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public TradeDto getTrade(Long id) {
        return DtoMapper.toTradeDto(findTradeOrThrow(id));
    }

    @Transactional
    public TradeDto bookTrade(BookTradeRequest req) {
        Trade saved = bookTradeInternal(req, Collections.emptySet());
        return DtoMapper.toTradeDto(saved);
    }

    @Transactional
    public TradeUploadResult uploadTradesCsv(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("EMPTY_FILE", "Trade CSV file is required and cannot be empty.");
        }

        List<TradeDto> accepted = new ArrayList<>();
        List<RowErrorDto> errors = new ArrayList<>();
        Set<String> seenRefsInFile = new HashSet<>();
        int totalRows = 0;

        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setIgnoreEmptyLines(true)
                .setTrim(true)
                .build();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8));
             CSVParser parser = format.parse(reader)) {

            Map<String, Integer> headerMap = normalizeHeaders(parser.getHeaderMap());
            List<String> missing = REQUIRED_CSV_HEADERS.stream()
                    .filter(h -> !headerMap.containsKey(h))
                    .toList();
            if (!missing.isEmpty()) {
                throw new BusinessException("MISSING_HEADERS",
                        "Missing required CSV headers: " + String.join(", ", missing));
            }

            for (CSVRecord record : parser) {
                totalRows++;
                int rowNum = (int) record.getRecordNumber();
                String rawRef = getCsvField(record, headerMap, "trade_ref");
                try {
                    BookTradeRequest req = parseTradeRow(record, headerMap);
                    Trade saved = bookTradeInternal(req, seenRefsInFile);
                    tradeRepository.flush();
                    holdingRepository.flush();
                    seenRefsInFile.add(saved.getTradeRef().toUpperCase(Locale.ROOT));
                    accepted.add(DtoMapper.toTradeDto(saved));
                } catch (BusinessException ex) {
                    errors.add(new RowErrorDto(rowNum, rawRef, ex.getMessage()));
                }
            }
        } catch (IOException ex) {
            throw new BusinessException("CSV_READ_ERROR", "Unable to read trade CSV file: " + ex.getMessage());
        }

        return new TradeUploadResult(totalRows, accepted.size(), errors.size(), accepted, errors);
    }

    @Transactional
    public TradeDto matchTrade(Long id) {
        Trade trade = findTradeOrThrow(id);
        if (trade.getStatus() != TradeStatus.BOOKED) {
            throw new BusinessException("INVALID_TRANSITION",
                    "Only BOOKED trades can be matched. Current status: " + trade.getStatus());
        }
        trade.setStatus(TradeStatus.MATCHED);
        return DtoMapper.toTradeDto(tradeRepository.save(trade));
    }

    @Transactional
    public TradeDto settleTrade(Long id) {
        Trade trade = findTradeOrThrow(id);
        if (trade.getStatus() != TradeStatus.BOOKED && trade.getStatus() != TradeStatus.MATCHED) {
            throw new BusinessException("INVALID_TRANSITION",
                    "Only BOOKED or MATCHED trades can be settled. Current status: " + trade.getStatus());
        }

        Holding holding = holdingRepository
                .findByAccountIdAndSecurityId(trade.getAccount().getId(), trade.getSecurity().getId())
                .orElseGet(() -> {
                    Holding h = new Holding();
                    h.setAccount(trade.getAccount());
                    h.setSecurity(trade.getSecurity());
                    h.setSettledQty(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
                    h.setPendingQty(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
                    h.setAvgCost(BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP));
                    return h;
                });

        BigDecimal qty = trade.getQuantity();
        if (trade.getSide() == TradeSide.BUY) {
            BigDecimal oldSettled = holding.getSettledQty();
            BigDecimal oldCostBasis = oldSettled.multiply(holding.getAvgCost());
            BigDecimal newCostBasis = oldCostBasis.add(qty.multiply(trade.getPrice()));
            BigDecimal newSettled = oldSettled.add(qty).setScale(4, RoundingMode.HALF_UP);
            BigDecimal newAvgCost = newCostBasis.divide(newSettled, 6, RoundingMode.HALF_UP);

            holding.setPendingQty(holding.getPendingQty().subtract(qty).setScale(4, RoundingMode.HALF_UP));
            holding.setSettledQty(newSettled);
            holding.setAvgCost(newAvgCost);
        } else {
            BigDecimal oldSettled = holding.getSettledQty();
            if (oldSettled.compareTo(qty) < 0) {
                throw new BusinessException("OVERSELL",
                        "Cannot settle SELL trade " + trade.getTradeRef() + ": settled qty " + oldSettled + " < " + qty);
            }
            BigDecimal newSettled = oldSettled.subtract(qty).setScale(4, RoundingMode.HALF_UP);
            holding.setPendingQty(holding.getPendingQty().add(qty).setScale(4, RoundingMode.HALF_UP));
            holding.setSettledQty(newSettled);
            if (newSettled.compareTo(BigDecimal.ZERO) == 0) {
                holding.setAvgCost(BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP));
            }
        }
        holding.setUpdatedAt(Instant.now());
        holdingRepository.save(holding);

        CashLedgerEntry entry = new CashLedgerEntry();
        entry.setAccount(trade.getAccount());
        entry.setEntryType(CashEntryType.TRADE_SETTLEMENT);
        entry.setCurrency(trade.getAccount().getCurrency());
        entry.setAmount(trade.getSide() == TradeSide.BUY ? trade.getNetAmount().negate() : trade.getNetAmount());
        entry.setValueDate(trade.getSettlementDate());
        entry.setReferenceType(ReferenceType.TRADE);
        entry.setReferenceId(trade.getId());
        entry.setDescription(trade.getSide() + " " + trade.getQuantity().stripTrailingZeros().toPlainString()
                + " " + trade.getSecurity().getSymbol() + " @ " + trade.getPrice().stripTrailingZeros().toPlainString()
                + " (" + trade.getTradeRef() + ")");
        cashLedgerRepository.save(entry);

        trade.setStatus(TradeStatus.SETTLED);
        trade.setSettledAt(Instant.now());
        return DtoMapper.toTradeDto(tradeRepository.save(trade));
    }

    @Transactional
    public TradeDto failTrade(Long id, String notes) {
        return closeUnsettledTrade(id, TradeStatus.FAILED, notes);
    }

    @Transactional
    public TradeDto cancelTrade(Long id, String notes) {
        return closeUnsettledTrade(id, TradeStatus.CANCELLED, notes);
    }

    private TradeDto closeUnsettledTrade(Long id, TradeStatus target, String notes) {
        Trade trade = findTradeOrThrow(id);
        if (trade.getStatus() != TradeStatus.BOOKED && trade.getStatus() != TradeStatus.MATCHED) {
            throw new BusinessException("INVALID_TRANSITION",
                    "Only BOOKED or MATCHED trades can be marked " + target + ". Current status: " + trade.getStatus());
        }

        holdingRepository.findByAccountIdAndSecurityId(trade.getAccount().getId(), trade.getSecurity().getId())
                .ifPresent(holding -> {
                    BigDecimal qty = trade.getQuantity();
                    if (trade.getSide() == TradeSide.BUY) {
                        holding.setPendingQty(holding.getPendingQty().subtract(qty).setScale(4, RoundingMode.HALF_UP));
                    } else {
                        holding.setPendingQty(holding.getPendingQty().add(qty).setScale(4, RoundingMode.HALF_UP));
                    }
                    holding.setUpdatedAt(Instant.now());
                    holdingRepository.save(holding);
                });

        trade.setStatus(target);
        if (notes != null && !notes.isBlank()) {
            String trimmed = notes.trim();
            trade.setNotes(trimmed.length() > 500 ? trimmed.substring(0, 500) : trimmed);
        }
        return DtoMapper.toTradeDto(tradeRepository.save(trade));
    }

    private Trade bookTradeInternal(BookTradeRequest req, Set<String> seenRefsInFile) {
        if (req == null) {
            throw new BusinessException("INVALID_REQUEST", "Trade request body is required.");
        }
        String tradeRef = requireText(req.tradeRef(), "trade_ref", 32).toUpperCase(Locale.ROOT);
        String refKey = tradeRef.toUpperCase(Locale.ROOT);
        if (seenRefsInFile.contains(refKey)) {
            throw new BusinessException("DUPLICATE_TRADE_REF",
                    "Duplicate trade_ref within uploaded CSV: " + tradeRef);
        }
        if (tradeRepository.existsByTradeRefIgnoreCase(tradeRef)) {
            throw new BusinessException("DUPLICATE_TRADE_REF",
                    "Trade reference already exists: " + tradeRef);
        }

        String accountCode = requireText(req.accountCode(), "account_code", 32);
        Account account = accountRepository.findByAccountCodeIgnoreCase(accountCode)
                .orElseThrow(() -> new BusinessException("ACCOUNT_NOT_FOUND",
                        "Account not found: " + accountCode));
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new BusinessException("ACCOUNT_INACTIVE",
                    "Account is not ACTIVE: " + account.getAccountCode() + " (" + account.getStatus() + ")");
        }

        String symbol = requireText(req.symbol(), "symbol", 20);
        Security security = securityRepository.findBySymbolIgnoreCase(symbol)
                .orElseThrow(() -> new BusinessException("SECURITY_NOT_FOUND",
                        "Security not found: " + symbol));
        if (!security.isActive()) {
            throw new BusinessException("SECURITY_INACTIVE",
                    "Security is inactive: " + security.getSymbol());
        }

        TradeSide side = parseSide(req.side());
        BigDecimal quantity = validateDecimal(req.quantity(), "quantity", 4, true, false);
        BigDecimal price = validateDecimal(req.price(), "price", 6, false, true);
        BigDecimal fees = req.fees() == null
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : validateDecimal(req.fees(), "fees", 2, false, true);

        String counterparty = requireText(req.counterparty(), "counterparty", 100);
        LocalDate tradeDate = req.tradeDate();
        if (tradeDate == null) {
            throw new BusinessException("VALIDATION_ERROR", "trade_date is required.");
        }

        LocalDate expectedTPlus1 = BusinessDayCalculator.nextBusinessDay(tradeDate);
        LocalDate settlementDate;
        if (req.settlementDate() == null) {
            settlementDate = expectedTPlus1;
        } else {
            settlementDate = req.settlementDate();
            if (!BusinessDayCalculator.isBusinessDay(settlementDate)) {
                throw new BusinessException("WEEKEND_SETTLEMENT",
                        "Settlement date " + settlementDate + " falls on a weekend. Expected T+1 business day " + expectedTPlus1 + ".");
            }
            if (settlementDate.isBefore(tradeDate)) {
                throw new BusinessException("INVALID_SETTLEMENT_DATE",
                        "Settlement date " + settlementDate + " cannot be before trade date " + tradeDate + ".");
            }
        }

        // Overselling check: available = settled_qty - open_pending_sell_qty
        Holding holding = holdingRepository
                .findByAccountIdAndSecurityId(account.getId(), security.getId())
                .orElse(null);

        if (side == TradeSide.SELL) {
            BigDecimal settledQty = holding != null ? holding.getSettledQty() : BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
            BigDecimal openPendingSells = tradeRepository.sumQuantityByAccountSecuritySideAndStatuses(
                    account.getId(), security.getId(), TradeSide.SELL, OPEN_STATUSES);
            BigDecimal available = settledQty.subtract(openPendingSells);
            if (quantity.compareTo(available) > 0) {
                throw new BusinessException("OVERSELL",
                        "Oversell check failed for " + account.getAccountCode() + " / " + security.getSymbol()
                                + ": settled=" + settledQty.stripTrailingZeros().toPlainString()
                                + ", pending sells=" + openPendingSells.stripTrailingZeros().toPlainString()
                                + ", available=" + available.stripTrailingZeros().toPlainString()
                                + ", requested=" + quantity.stripTrailingZeros().toPlainString());
            }
        }

        BigDecimal grossAmount = quantity.multiply(price).setScale(2, RoundingMode.HALF_UP);
        BigDecimal netAmount = side == TradeSide.BUY ? grossAmount.add(fees) : grossAmount.subtract(fees);

        Trade trade = new Trade();
        trade.setTradeRef(tradeRef);
        trade.setAccount(account);
        trade.setSecurity(security);
        trade.setSide(side);
        trade.setQuantity(quantity);
        trade.setPrice(price);
        trade.setFees(fees);
        trade.setGrossAmount(grossAmount);
        trade.setNetAmount(netAmount);
        trade.setCounterparty(counterparty);
        trade.setTradeDate(tradeDate);
        trade.setSettlementDate(settlementDate);
        trade.setStatus(TradeStatus.BOOKED);
        if (req.notes() != null && !req.notes().isBlank()) {
            String notes = req.notes().trim();
            trade.setNotes(notes.length() > 500 ? notes.substring(0, 500) : notes);
        }

        Trade saved = tradeRepository.save(trade);

        if (holding == null) {
            holding = new Holding();
            holding.setAccount(account);
            holding.setSecurity(security);
            holding.setSettledQty(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
            holding.setPendingQty(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
            holding.setAvgCost(BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP));
        }
        BigDecimal pendingDelta = side == TradeSide.BUY ? quantity : quantity.negate();
        holding.setPendingQty(holding.getPendingQty().add(pendingDelta).setScale(4, RoundingMode.HALF_UP));
        holding.setUpdatedAt(Instant.now());
        holdingRepository.save(holding);

        return saved;
    }

    private BookTradeRequest parseTradeRow(CSVRecord record, Map<String, Integer> headerMap) {
        String tradeRef = getCsvField(record, headerMap, "trade_ref");
        String accountCode = getCsvField(record, headerMap, "account_code");
        String symbol = getCsvField(record, headerMap, "symbol");
        String side = getCsvField(record, headerMap, "side");
        BigDecimal quantity = parseBigDecimal(getCsvField(record, headerMap, "quantity"), "quantity");
        BigDecimal price = parseBigDecimal(getCsvField(record, headerMap, "price"), "price");
        String feesStr = getCsvField(record, headerMap, "fees");
        BigDecimal fees = (feesStr == null || feesStr.isBlank()) ? null : parseBigDecimal(feesStr, "fees");
        String counterparty = getCsvField(record, headerMap, "counterparty");
        LocalDate tradeDate = parseDate(getCsvField(record, headerMap, "trade_date"), "trade_date", true);
        LocalDate settlementDate = parseDate(getCsvField(record, headerMap, "settlement_date"), "settlement_date", false);
        String notes = getCsvField(record, headerMap, "notes");

        return new BookTradeRequest(tradeRef, accountCode, symbol, side, quantity, price, fees,
                counterparty, tradeDate, settlementDate, notes);
    }

    private Trade findTradeOrThrow(Long id) {
        return tradeRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Trade not found: " + id));
    }

    static Map<String, Integer> normalizeHeaders(Map<String, Integer> raw) {
        Map<String, Integer> out = new HashMap<>();
        if (raw != null) {
            raw.forEach((k, v) -> out.put(k.trim().toLowerCase(Locale.ROOT), v));
        }
        return out;
    }

    static String getCsvField(CSVRecord record, Map<String, Integer> headerMap, String key) {
        Integer idx = headerMap.get(key);
        if (idx == null || idx >= record.size()) {
            return null;
        }
        String val = record.get(idx);
        return val == null ? null : val.trim();
    }

    static String requireText(String val, String field, int maxLen) {
        if (val == null || val.isBlank()) {
            throw new BusinessException("VALIDATION_ERROR", field + " is required.");
        }
        String trimmed = val.trim();
        if (trimmed.length() > maxLen) {
            throw new BusinessException("VALIDATION_ERROR", field + " exceeds max length of " + maxLen + ".");
        }
        return trimmed;
    }

    static TradeSide parseSide(String val) {
        if (val == null || val.isBlank()) {
            throw new BusinessException("VALIDATION_ERROR", "side is required (BUY or SELL).");
        }
        try {
            return TradeSide.valueOf(val.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("VALIDATION_ERROR", "Invalid side '" + val + "'. Must be BUY or SELL.");
        }
    }

    static BigDecimal parseBigDecimal(String raw, String field) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessException("VALIDATION_ERROR", field + " is required.");
        }
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException ex) {
            throw new BusinessException("VALIDATION_ERROR", "Invalid decimal value for " + field + ": '" + raw + "'.");
        }
    }

    static BigDecimal validateDecimal(BigDecimal val, String field, int maxScale, boolean strictlyPositive, boolean allowZero) {
        if (val == null) {
            throw new BusinessException("VALIDATION_ERROR", field + " is required.");
        }
        if (strictlyPositive && val.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("VALIDATION_ERROR", field + " must be greater than 0.");
        }
        if (!allowZero && !strictlyPositive && val.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("VALIDATION_ERROR", field + " cannot be negative.");
        }
        if (allowZero && val.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("VALIDATION_ERROR", field + " cannot be negative.");
        }
        BigDecimal stripped = val.stripTrailingZeros();
        if (stripped.scale() > maxScale) {
            throw new BusinessException("VALIDATION_ERROR", field + " supports at most " + maxScale + " decimal places.");
        }
        return val.setScale(maxScale, RoundingMode.HALF_UP);
    }

    static LocalDate parseDate(String raw, String field, boolean required) {
        if (raw == null || raw.isBlank()) {
            if (required) {
                throw new BusinessException("VALIDATION_ERROR", field + " is required (YYYY-MM-DD).");
            }
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException ex) {
            throw new BusinessException("VALIDATION_ERROR", "Invalid date for " + field + ": '" + raw + "'. Expected YYYY-MM-DD.");
        }
    }
}
