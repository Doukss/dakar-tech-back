package com.wallet.dakar.service;

import com.wallet.dakar.model.Transaction;
import com.wallet.dakar.model.TransactionType;
import com.wallet.dakar.model.User;
import com.wallet.dakar.repository.TransactionRepository;
import com.wallet.dakar.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;

    public TransactionService(TransactionRepository transactionRepository, UserRepository userRepository) {
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<Transaction> getUserTransactions(User user) {
        return transactionRepository.findBySenderOrReceiverOrderByTimestampDesc(user, user);
    }

    @Transactional
    public Transaction performTransfer(User sender, String receiverAccountNumber, Double amount) {
        if (sender.isSuspended()) {
            throw new IllegalStateException("Votre compte est suspendu. Impossible d'effectuer des transactions.");
        }

        if (amount <= 0) {
            throw new IllegalArgumentException("Le montant du virement doit être supérieur à zéro.");
        }

        if (sender.getBalance() < amount) {
            throw new IllegalArgumentException("Solde insuffisant pour effectuer ce virement.");
        }

        User receiver = userRepository.findByAccountNumber(receiverAccountNumber)
                .orElseThrow(() -> new IllegalArgumentException("Compte destinataire inexistant."));

        if (receiver.isSuspended()) {
            throw new IllegalStateException("Le compte du destinataire est suspendu.");
        }

        if (sender.getId().equals(receiver.getId())) {
            throw new IllegalArgumentException("Impossible d'effectuer un virement vers votre propre compte.");
        }

        // Effectuer le transfert
        sender.setBalance(sender.getBalance() - amount);
        receiver.setBalance(receiver.getBalance() + amount);

        userRepository.save(sender);
        userRepository.save(receiver);

        Transaction transaction = new Transaction(sender, receiver, amount, TransactionType.VIREMENT);
        return transactionRepository.save(transaction);
    }

    public Double getTotalVolumeTransacted() {
        return transactionRepository.sumTotalVolumeTransacted();
    }
}
