package com.wallet.dakar.repository;

import com.wallet.dakar.model.Transaction;
import com.wallet.dakar.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {
    List<Transaction> findBySenderOrReceiverOrderByTimestampDesc(User sender, User receiver);

    @Query("SELECT COALESCE(SUM(t.amount), 0.0) FROM Transaction t WHERE t.type = 'VIREMENT'")
    Double sumTotalVolumeTransacted();
}
