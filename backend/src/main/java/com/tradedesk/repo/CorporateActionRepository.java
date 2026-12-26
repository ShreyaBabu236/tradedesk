package com.tradedesk.repo;

import com.tradedesk.domain.CorporateAction;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CorporateActionRepository extends JpaRepository<CorporateAction, Long> {
    boolean existsByActionRefIgnoreCase(String actionRef);
    List<CorporateAction> findAllByOrderByRecordDateDescIdDesc();
}
