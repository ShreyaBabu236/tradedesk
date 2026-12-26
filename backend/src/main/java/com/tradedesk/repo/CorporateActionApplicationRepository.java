package com.tradedesk.repo;

import com.tradedesk.domain.CorporateActionApplication;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CorporateActionApplicationRepository extends JpaRepository<CorporateActionApplication, Long> {
    List<CorporateActionApplication> findByCorporateActionIdOrderByIdAsc(Long corporateActionId);
}
