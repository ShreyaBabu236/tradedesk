package com.tradedesk.repo;

import com.tradedesk.domain.Enums.BreakStatus;
import com.tradedesk.domain.Enums.BreakType;
import com.tradedesk.domain.ReconBreak;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconBreakRepository extends JpaRepository<ReconBreak, Long> {
    List<ReconBreak> findAllByOrderByDetectedDateDescIdDesc();
    Optional<ReconBreak> findFirstByTradeRefAndBreakTypeAndStatusIn(
            String tradeRef, BreakType breakType, Collection<BreakStatus> statuses);
    long countByStatusIn(Collection<BreakStatus> statuses);
}
