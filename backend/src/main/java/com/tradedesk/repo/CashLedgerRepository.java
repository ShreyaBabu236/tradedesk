package com.tradedesk.repo;

import com.tradedesk.domain.CashLedgerEntry;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CashLedgerRepository extends JpaRepository<CashLedgerEntry, Long> {
    List<CashLedgerEntry> findAllByOrderByValueDateDescIdDesc();

    @Query("SELECT COALESCE(SUM(c.amount), 0) FROM CashLedgerEntry c WHERE c.account.id = :accountId")
    BigDecimal sumBalanceByAccountId(@Param("accountId") Long accountId);

    @Query("SELECT COALESCE(SUM(c.amount), 0) FROM CashLedgerEntry c")
    BigDecimal sumTotalBalance();
}
