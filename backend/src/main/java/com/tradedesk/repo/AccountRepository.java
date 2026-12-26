package com.tradedesk.repo;

import com.tradedesk.domain.Account;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRepository extends JpaRepository<Account, Long> {
    Optional<Account> findByAccountCodeIgnoreCase(String accountCode);
    List<Account> findAllByOrderByAccountCodeAsc();
}
