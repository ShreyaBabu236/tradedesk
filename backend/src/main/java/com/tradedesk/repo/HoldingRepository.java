package com.tradedesk.repo;

import com.tradedesk.domain.Holding;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HoldingRepository extends JpaRepository<Holding, Long> {
    Optional<Holding> findByAccountIdAndSecurityId(Long accountId, Long securityId);
    List<Holding> findAllByOrderByAccountAccountCodeAscSecuritySymbolAsc();
}
