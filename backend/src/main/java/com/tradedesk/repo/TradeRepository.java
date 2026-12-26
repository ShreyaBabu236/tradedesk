package com.tradedesk.repo;

import com.tradedesk.domain.Enums.TradeSide;
import com.tradedesk.domain.Enums.TradeStatus;
import com.tradedesk.domain.Trade;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TradeRepository extends JpaRepository<Trade, Long> {
    Optional<Trade> findByTradeRefIgnoreCase(String tradeRef);
    boolean existsByTradeRefIgnoreCase(String tradeRef);
    List<Trade> findAllByOrderByTradeDateDescIdDesc();
    List<Trade> findByStatusInOrderByTradeDateDescIdDesc(Collection<TradeStatus> statuses);
    List<Trade> findByTradeDateBetweenAndStatusNot(LocalDate start, LocalDate end, TradeStatus excluded);

    @Query("""
            SELECT COALESCE(SUM(t.quantity), 0)
            FROM Trade t
            WHERE t.account.id = :accountId
              AND t.security.id = :securityId
              AND t.side = :side
              AND t.status IN :statuses
            """)
    BigDecimal sumQuantityByAccountSecuritySideAndStatuses(
            @Param("accountId") Long accountId,
            @Param("securityId") Long securityId,
            @Param("side") TradeSide side,
            @Param("statuses") Collection<TradeStatus> statuses);

    @Query("""
            SELECT COALESCE(SUM(CASE WHEN t.side = 'BUY' THEN t.quantity ELSE -t.quantity END), 0)
            FROM Trade t
            WHERE t.account.id = :accountId
              AND t.security.id = :securityId
              AND t.status = 'SETTLED'
              AND t.settlementDate <= :asOfDate
            """)
    BigDecimal sumSettledQtyAsOf(
            @Param("accountId") Long accountId,
            @Param("securityId") Long securityId,
            @Param("asOfDate") LocalDate asOfDate);

    @Query("""
            SELECT DISTINCT t.account.id
            FROM Trade t
            WHERE t.security.id = :securityId
              AND t.status = 'SETTLED'
              AND t.settlementDate <= :asOfDate
            """)
    List<Long> findDistinctAccountIdsWithSettledTradesAsOf(
            @Param("securityId") Long securityId,
            @Param("asOfDate") LocalDate asOfDate);

    List<Trade> findByAccountIdAndSecurityIdOrderByIdAsc(Long accountId, Long securityId);

    long countByStatus(TradeStatus status);
}
