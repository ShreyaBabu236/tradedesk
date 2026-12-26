package com.tradedesk.web;

import com.tradedesk.repo.AccountRepository;
import com.tradedesk.repo.CashLedgerRepository;
import com.tradedesk.repo.SecurityRepository;
import com.tradedesk.service.DtoMapper;
import com.tradedesk.web.Dtos.AccountDto;
import com.tradedesk.web.Dtos.SecurityDto;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ReferenceController {

    private final AccountRepository accountRepository;
    private final SecurityRepository securityRepository;
    private final CashLedgerRepository cashLedgerRepository;

    public ReferenceController(
            AccountRepository accountRepository,
            SecurityRepository securityRepository,
            CashLedgerRepository cashLedgerRepository
    ) {
        this.accountRepository = accountRepository;
        this.securityRepository = securityRepository;
        this.cashLedgerRepository = cashLedgerRepository;
    }

    @GetMapping("/accounts")
    public List<AccountDto> listAccounts() {
        return accountRepository.findAllByOrderByAccountCodeAsc().stream()
                .map(a -> DtoMapper.toAccountDto(a, cashLedgerRepository.sumBalanceByAccountId(a.getId())))
                .toList();
    }

    @GetMapping("/securities")
    public List<SecurityDto> listSecurities() {
        return securityRepository.findAllByOrderBySymbolAsc().stream()
                .map(DtoMapper::toSecurityDto)
                .toList();
    }
}
