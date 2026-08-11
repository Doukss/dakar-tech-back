package com.wallet.dakar.service;

import com.wallet.dakar.model.*;
import com.wallet.dakar.repository.LoanInstallmentRepository;
import com.wallet.dakar.repository.LoanRepository;
import com.wallet.dakar.repository.TransactionRepository;
import com.wallet.dakar.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class LoanService {

    private final LoanRepository loanRepository;
    private final LoanInstallmentRepository installmentRepository;
    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;
    private final CreditScoringService creditScoringService;

    public LoanService(LoanRepository loanRepository,
                       LoanInstallmentRepository installmentRepository,
                       UserRepository userRepository,
                       TransactionRepository transactionRepository,
                       CreditScoringService creditScoringService) {
        this.loanRepository = loanRepository;
        this.installmentRepository = installmentRepository;
        this.userRepository = userRepository;
        this.transactionRepository = transactionRepository;
        this.creditScoringService = creditScoringService;
    }

    @Transactional
    public Loan requestLoan(User client, Double amountRequested, Integer durationMonths, String reason) {
        if (client.isSuspended()) {
            throw new IllegalStateException("Votre compte est suspendu. Demande de prêt refusée.");
        }

        if (amountRequested <= 0) {
            throw new IllegalArgumentException("Le montant demandé doit être supérieur à zéro.");
        }

        if (durationMonths <= 0) {
            throw new IllegalArgumentException("La durée de remboursement doit être supérieure à zéro.");
        }

        // Vérifier si le client a déjà une demande en attente
        List<Loan> pendingLoans = loanRepository.findByClient(client).stream()
                .filter(l -> l.getStatus() == LoanStatus.EN_ATTENTE)
                .toList();

        if (!pendingLoans.isEmpty()) {
            throw new IllegalStateException("Vous avez déjà une demande de prêt en cours d'étude.");
        }

        Loan loan = new Loan(client, amountRequested, reason, durationMonths);
        return loanRepository.save(loan);
    }

    @Transactional(readOnly = true)
    public List<Loan> getPendingLoans() {
        List<Loan> pending = loanRepository.findByStatus(LoanStatus.EN_ATTENTE);
        // Mettre à jour les scores des clients des demandes en attente
        for (Loan l : pending) {
            creditScoringService.calculateAndUpdateScore(l.getClient());
        }
        return pending;
    }

    @Transactional(readOnly = true)
    public List<Loan> getClientLoans(User client) {
        // Recalculer le score du client
        creditScoringService.calculateAndUpdateScore(client);
        return loanRepository.findByClient(client);
    }

    @Transactional
    public Loan approveLoan(Long loanId) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new IllegalArgumentException("Demande de prêt introuvable."));

        if (loan.getStatus() != LoanStatus.EN_ATTENTE) {
            throw new IllegalStateException("Ce prêt n'est pas en attente d'approbation.");
        }

        User client = loan.getClient();
        if (client.isSuspended()) {
            throw new IllegalStateException("Le compte du client est suspendu.");
        }

        // Intérêt simple de 5%
        double totalInterest = loan.getAmountRequested() * 0.05;
        double totalToReimburse = loan.getAmountRequested() + totalInterest;

        loan.setStatus(LoanStatus.VALIDE);
        loan.setAmountRemaining(totalToReimburse);

        // Créditer le client
        client.setBalance(client.getBalance() + loan.getAmountRequested());
        userRepository.save(client);

        // Générer l'échéancier
        double installmentAmount = totalToReimburse / loan.getDurationMonths();
        List<LoanInstallment> installments = new ArrayList<>();
        
        for (int i = 1; i <= loan.getDurationMonths(); i++) {
            LocalDate dueDate = LocalDate.now().plusMonths(i);
            LoanInstallment installment = new LoanInstallment(loan, dueDate, installmentAmount);
            installments.add(installment);
        }

        loan.setInstallments(installments);
        Loan savedLoan = loanRepository.save(loan);

        // Enregistrer la transaction de prêt (versement au client)
        Transaction transaction = new Transaction(null, client, loan.getAmountRequested(), TransactionType.PREST);
        transactionRepository.save(transaction);

        // Recalculer le score après avoir ajouté un prêt
        creditScoringService.calculateAndUpdateScore(client);

        return savedLoan;
    }

    @Transactional
    public Loan rejectLoan(Long loanId) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new IllegalArgumentException("Demande de prêt introuvable."));

        if (loan.getStatus() != LoanStatus.EN_ATTENTE) {
            throw new IllegalStateException("Ce prêt n'est pas en attente d'approbation.");
        }

        loan.setStatus(LoanStatus.REJETE);
        return loanRepository.save(loan);
    }

    @Transactional
    public LoanInstallment repayInstallment(Long installmentId, User client) {
        if (client.isSuspended()) {
            throw new IllegalStateException("Votre compte est suspendu. Impossible d'effectuer un remboursement.");
        }

        LoanInstallment installment = installmentRepository.findById(installmentId)
                .orElseThrow(() -> new IllegalArgumentException("Échéance de prêt introuvable."));

        if (installment.getStatus() == InstallmentStatus.PAYE) {
            throw new IllegalStateException("Cette échéance a déjà été réglée.");
        }

        Loan loan = installment.getLoan();
        if (!loan.getClient().getId().equals(client.getId())) {
            throw new IllegalArgumentException("Cette échéance ne vous appartient pas.");
        }

        if (client.getBalance() < installment.getAmount()) {
            throw new IllegalArgumentException("Solde insuffisant pour rembourser cette échéance.");
        }

        // Mettre à jour le solde du client
        client.setBalance(client.getBalance() - installment.getAmount());
        userRepository.save(client);

        // Mettre à jour l'échéance
        installment.setStatus(InstallmentStatus.PAYE);
        installment.setPaidAt(LocalDateTime.now());
        installment.setPaidAmount(installment.getAmount());
        installmentRepository.save(installment);

        // Mettre à jour le montant restant
        double remaining = loan.getAmountRemaining() - installment.getAmount();
        loan.setAmountRemaining(Math.max(0.0, remaining));

        // Vérifier si toutes les échéances sont payées
        boolean allPaid = loan.getInstallments().stream()
                .allMatch(inst -> inst.getStatus() == InstallmentStatus.PAYE);

        if (allPaid) {
            loan.setStatus(LoanStatus.TERMINE);
            loan.setAmountRemaining(0.0);
        } else {
            // S'il reste des échéances, vérifier si le prêt est toujours en retard
            boolean stillLate = loan.getInstallments().stream()
                    .anyMatch(inst -> inst.getStatus() == InstallmentStatus.RETARD_DE_PAIEMENT);
            loan.setStatus(stillLate ? LoanStatus.RETARD_DE_PAIEMENT : LoanStatus.VALIDE);
        }
        loanRepository.save(loan);

        // Enregistrer la transaction de remboursement
        Transaction transaction = new Transaction(client, null, installment.getAmount(), TransactionType.REMBOURSEMENT);
        transactionRepository.save(transaction);

        // Recalculer le score du client
        creditScoringService.calculateAndUpdateScore(client);

        return installment;
    }

    @Transactional
    public Loan repayTotalLoan(Long loanId, User client) {
        if (client.isSuspended()) {
            throw new IllegalStateException("Votre compte est suspendu. Impossible d'effectuer un remboursement.");
        }

        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new IllegalArgumentException("Prêt introuvable."));

        if (!loan.getClient().getId().equals(client.getId())) {
            throw new IllegalArgumentException("Ce prêt ne vous appartient pas.");
        }

        if (loan.getStatus() == LoanStatus.TERMINE || loan.getAmountRemaining() <= 0) {
            throw new IllegalStateException("Ce prêt est déjà entièrement remboursé.");
        }

        double remainingAmount = loan.getAmountRemaining();
        if (client.getBalance() < remainingAmount) {
            throw new IllegalArgumentException("Solde insuffisant pour effectuer le remboursement total.");
        }

        // Mettre à jour le solde
        client.setBalance(client.getBalance() - remainingAmount);
        userRepository.save(client);

        // Marquer toutes les échéances non réglées comme payées
        for (LoanInstallment inst : loan.getInstallments()) {
            if (inst.getStatus() != InstallmentStatus.PAYE) {
                inst.setStatus(InstallmentStatus.PAYE);
                inst.setPaidAt(LocalDateTime.now());
                inst.setPaidAmount(inst.getAmount());
                installmentRepository.save(inst);
            }
        }

        loan.setAmountRemaining(0.0);
        loan.setStatus(LoanStatus.TERMINE);
        loanRepository.save(loan);

        // Enregistrer la transaction
        Transaction transaction = new Transaction(client, null, remainingAmount, TransactionType.REMBOURSEMENT);
        transactionRepository.save(transaction);

        // Recalculer le score du client
        creditScoringService.calculateAndUpdateScore(client);

        return loan;
    }

    public long getLateLoansCount() {
        // Compter les prêts qui ont le statut RETARD_DE_PAIEMENT ou qui ont des échéances dépassées non payées.
        // On fait une passe rapide sur tous les prêts actifs pour s'assurer que les statuts sont à jour.
        List<Loan> activeLoans = loanRepository.findAll().stream()
                .filter(l -> l.getStatus() == LoanStatus.VALIDE || l.getStatus() == LoanStatus.RETARD_DE_PAIEMENT)
                .toList();
        
        long count = 0;
        for (Loan loan : activeLoans) {
            boolean isLate = false;
            for (LoanInstallment inst : loan.getInstallments()) {
                if (inst.getStatus() == InstallmentStatus.EN_ATTENTE && LocalDate.now().isAfter(inst.getDueDate())) {
                    inst.setStatus(InstallmentStatus.RETARD_DE_PAIEMENT);
                    installmentRepository.save(inst);
                }
                if (inst.getStatus() == InstallmentStatus.RETARD_DE_PAIEMENT) {
                    isLate = true;
                }
            }
            if (isLate) {
                if (loan.getStatus() != LoanStatus.RETARD_DE_PAIEMENT) {
                    loan.setStatus(LoanStatus.RETARD_DE_PAIEMENT);
                    loanRepository.save(loan);
                }
                count++;
            } else {
                if (loan.getStatus() == LoanStatus.RETARD_DE_PAIEMENT) {
                    loan.setStatus(LoanStatus.VALIDE);
                    loanRepository.save(loan);
                }
            }
        }
        return count;
    }
}
