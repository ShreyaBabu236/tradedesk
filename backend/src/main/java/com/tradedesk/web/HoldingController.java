package com.tradedesk.web;

import com.tradedesk.service.HoldingService;
import com.tradedesk.web.Dtos.CashLedgerDto;
import com.tradedesk.web.Dtos.HoldingDto;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class HoldingController {

    private final HoldingService holdingService;

    public HoldingController(HoldingService holdingService) {
        this.holdingService = holdingService;
    }

    @GetMapping("/holdings")
    public List<HoldingDto> listHoldings(
            @RequestParam(required = false) String accountCode,
            @RequestParam(required = false) String symbol
    ) {
        return holdingService.listHoldings(accountCode, symbol);
    }

    @GetMapping("/cash-ledger")
    public List<CashLedgerDto> listCashLedger(
            @RequestParam(required = false) String accountCode
    ) {
        return holdingService.listCashLedger(accountCode);
    }
}
