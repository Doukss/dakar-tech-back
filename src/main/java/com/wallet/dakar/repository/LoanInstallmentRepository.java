package com.wallet.dakar.repository;

import com.wallet.dakar.model.LoanInstallment;
import com.wallet.dakar.model.InstallmentStatus;
import com.wallet.dakar.model.Loan;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface LoanInstallmentRepository extends JpaRepository<LoanInstallment, Long> {
    List<LoanInstallment> findByStatus(InstallmentStatus status);
    List<LoanInstallment> findByLoan(Loan loan);
}
