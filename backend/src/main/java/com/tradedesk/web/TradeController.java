package com.tradedesk.web;

import com.tradedesk.service.BusinessDayCalculator;
import com.tradedesk.service.TradeService;
import com.tradedesk.web.Dtos.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/trades")
public class TradeController {

    private final TradeService tradeService;

    public TradeController(TradeService tradeService) {
        this.tradeService = tradeService;
    }

    @GetMapping
    public List<TradeDto> listTrades(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String accountCode,
            @RequestParam(required = false) String symbol
    ) {
        return tradeService.listTrades(status, accountCode, symbol);
    }

    @GetMapping("/{id}")
    public TradeDto getTrade(@PathVariable Long id) {
        return tradeService.getTrade(id);
    }

    @GetMapping("/settlement-preview")
    public Map<String, String> previewSettlementDate(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tradeDate
    ) {
        LocalDate settle = BusinessDayCalculator.nextBusinessDay(tradeDate);
        return Map.of(
                "tradeDate", tradeDate.toString(),
                "settlementDate", settle.toString(),
                "dayOfWeek", settle.getDayOfWeek().name()
        );
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TradeDto bookTrade(@RequestBody BookTradeRequest req) {
        return tradeService.bookTrade(req);
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public TradeUploadResult uploadTrades(@RequestParam("file") MultipartFile file) {
        return tradeService.uploadTradesCsv(file);
    }

    @PostMapping("/{id}/match")
    public TradeDto matchTrade(@PathVariable Long id) {
        return tradeService.matchTrade(id);
    }

    @PostMapping("/{id}/settle")
    public TradeDto settleTrade(@PathVariable Long id) {
        return tradeService.settleTrade(id);
    }

    @PostMapping("/{id}/fail")
    public TradeDto failTrade(@PathVariable Long id, @RequestBody(required = false) TradeActionRequest req) {
        return tradeService.failTrade(id, req != null ? req.notes() : null);
    }

    @PostMapping("/{id}/cancel")
    public TradeDto cancelTrade(@PathVariable Long id, @RequestBody(required = false) TradeActionRequest req) {
        return tradeService.cancelTrade(id, req != null ? req.notes() : null);
    }
}
