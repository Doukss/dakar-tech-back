package com.wallet.dakar.repository;

import com.wallet.dakar.model.Loan;
import com.wallet.dakar.model.LoanStatus;
import com.wallet.dakar.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface LoanRepository extends JpaRepository<Loan, Long> {
    List<Loan> findByClient(User client);
    List<Loan> findByStatus(LoanStatus status);
}
