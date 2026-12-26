package com.tradedesk.repo;

import com.tradedesk.domain.Security;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SecurityRepository extends JpaRepository<Security, Long> {
    Optional<Security> findBySymbolIgnoreCase(String symbol);
    List<Security> findAllByOrderBySymbolAsc();
}
