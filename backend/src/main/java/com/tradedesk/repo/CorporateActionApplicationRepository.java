package com.tradedesk.repo;

import com.tradedesk.domain.CorporateActionApplication;
import com.tradedesk.domain.Enums.ApplicationEntryKind;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CorporateActionApplicationRepository extends JpaRepository<CorporateActionApplication, Long> {
    List<CorporateActionApplication> findByCorporateActionIdOrderByIdAsc(Long corporateActionId);

    List<CorporateActionApplication> findByCorporateActionIdAndEntryKindOrderByIdAsc(
            Long corporateActionId, ApplicationEntryKind entryKind);

    boolean existsByCorporateActionIdAndAccountIdAndEntryKind(
            Long corporateActionId, Long accountId, ApplicationEntryKind entryKind);

    @Query("""
            SELECT DISTINCT a.account.id
            FROM CorporateActionApplication a
            WHERE a.security.id = :securityId
              AND a.effectiveDate <= :asOfDate
              AND a.corporateAction.id <> :excludeActionId
            """)
    List<Long> findDistinctAccountIdsWithPriorApplicationsAsOf(
            @Param("securityId") Long securityId,
            @Param("asOfDate") LocalDate asOfDate,
            @Param("excludeActionId") Long excludeActionId);

    @Query("""
            SELECT COALESCE(SUM(a.wholeShareDelta), 0)
            FROM CorporateActionApplication a
            WHERE a.account.id = :accountId
              AND a.security.id = :securityId
              AND a.effectiveDate <= :asOfDate
              AND a.corporateAction.id <> :excludeActionId
            """)
    BigDecimal sumWholeShareDeltaAsOfExcludingAction(
            @Param("accountId") Long accountId,
            @Param("securityId") Long securityId,
            @Param("asOfDate") LocalDate asOfDate,
            @Param("excludeActionId") Long excludeActionId);

    @Query("""
            SELECT a
            FROM CorporateActionApplication a
            WHERE a.account.id = :accountId
              AND a.security.id = :securityId
              AND a.entryKind = 'APPLY'
              AND a.corporateAction.id <> :excludeActionId
              AND a.corporateAction.status = 'APPLIED'
            """)
    List<CorporateActionApplication> findOtherActiveAppliesForHolding(
            @Param("accountId") Long accountId,
            @Param("securityId") Long securityId,
            @Param("excludeActionId") Long excludeActionId);
}
