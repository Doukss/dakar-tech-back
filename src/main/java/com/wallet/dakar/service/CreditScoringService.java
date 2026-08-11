package com.wallet.dakar.service;

import com.wallet.dakar.model.*;
import com.wallet.dakar.repository.LoanInstallmentRepository;
import com.wallet.dakar.repository.LoanRepository;
import com.wallet.dakar.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class CreditScoringService {

    private final LoanRepository loanRepository;
    private final LoanInstallmentRepository installmentRepository;
    private final UserRepository userRepository;

    public CreditScoringService(LoanRepository loanRepository, 
                                LoanInstallmentRepository installmentRepository, 
                                UserRepository userRepository) {
        this.loanRepository = loanRepository;
        this.installmentRepository = installmentRepository;
        this.userRepository = userRepository;
    }

    /**
     * Traque les retards de paiement de manière dynamique pour l'utilisateur,
     * met à jour l'état des mensualités et des prêts en retard,
     * puis calcule le score de solvabilité.
     */
    @Transactional
    public CreditScore calculateAndUpdateScore(User user) {
        // 1. Récupérer tous les prêts du client
        List<Loan> loans = loanRepository.findByClient(user);
        
        boolean hasActiveLate = false;
        
        // Mettre à jour le statut des échéances dépassées et des prêts associés
        for (Loan loan : loans) {
            if (loan.getStatus() == LoanStatus.VALIDE || loan.getStatus() == LoanStatus.RETARD_DE_PAIEMENT) {
                boolean loanIsLate = false;
                for (LoanInstallment inst : loan.getInstallments()) {
                    if (inst.getStatus() == InstallmentStatus.EN_ATTENTE && LocalDate.now().isAfter(inst.getDueDate())) {
                        inst.setStatus(InstallmentStatus.RETARD_DE_PAIEMENT);
                        installmentRepository.save(inst);
                    }
                    if (inst.getStatus() == InstallmentStatus.RETARD_DE_PAIEMENT) {
                        loanIsLate = true;
                        hasActiveLate = true;
                    }
                }
                
                // Mettre à jour le statut du prêt
                LoanStatus targetStatus = loanIsLate ? LoanStatus.RETARD_DE_PAIEMENT : LoanStatus.VALIDE;
                if (loan.getStatus() != targetStatus) {
                    loan.setStatus(targetStatus);
                    loanRepository.save(loan);
                }
            }
        }

        // 2. Calcul du score
        int points = 100; // Base score

        for (Loan loan : loans) {
            for (LoanInstallment inst : loan.getInstallments()) {
                if (inst.getStatus() == InstallmentStatus.PAYE) {
                    if (inst.getPaidAt() != null) {
                        LocalDate paidDate = inst.getPaidAt().toLocalDate();
                        if (!paidDate.isAfter(inst.getDueDate())) {
                            // Payé à temps
                            points += 10;
                        } else {
                            // Payé en retard
                            long delayDays = ChronoUnit.DAYS.between(inst.getDueDate(), paidDate);
                            points -= (int) (delayDays * 5);
                        }
                    }
                } else if (inst.getStatus() == InstallmentStatus.RETARD_DE_PAIEMENT) {
                    // Non payé et en retard
                    long delayDays = ChronoUnit.DAYS.between(inst.getDueDate(), LocalDate.now());
                    points -= (int) (delayDays * 10);
                }
            }
        }

        // Limiter le score entre 0 et 100
        points = Math.max(0, Math.min(100, points));

        // Déterminer la catégorie
        CreditScore score;
        if (points >= 80) {
            score = CreditScore.EXCELLENT;
        } else if (points >= 50) {
            score = CreditScore.BON;
        } else if (points >= 20) {
            score = CreditScore.A_RISQUE;
        } else {
            score = CreditScore.MAUVAIS_PAYEUR;
        }

        // 3. Mettre à jour l'utilisateur si nécessaire
        if (user.getCreditScore() != score) {
            user.setCreditScore(score);
            userRepository.save(user);
        }

        return score;
    }
}
