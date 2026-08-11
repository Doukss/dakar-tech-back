package com.wallet.dakar.config;

import com.wallet.dakar.model.*;
import com.wallet.dakar.repository.LoanInstallmentRepository;
import com.wallet.dakar.repository.LoanRepository;
import com.wallet.dakar.repository.TransactionRepository;
import com.wallet.dakar.repository.UserRepository;
import com.wallet.dakar.service.CreditScoringService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;

@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final LoanRepository loanRepository;
    private final LoanInstallmentRepository installmentRepository;
    private final TransactionRepository transactionRepository;
    private final CreditScoringService creditScoringService;

    public DataInitializer(UserRepository userRepository,
                           LoanRepository loanRepository,
                           LoanInstallmentRepository installmentRepository,
                           TransactionRepository transactionRepository,
                           CreditScoringService creditScoringService) {
        this.userRepository = userRepository;
        this.loanRepository = loanRepository;
        this.installmentRepository = installmentRepository;
        this.transactionRepository = transactionRepository;
        this.creditScoringService = creditScoringService;
    }

    @Override
    public void run(String... args) throws Exception {
        if (userRepository.count() > 0) {
            return; // Déjà initialisé
        }

        System.out.println("=== INITIALISATION DES DONNÉES DAKAR-TECH WALLET ===");

        // 1. Créer l'Administrateur
        User admin = new User("admin", "admin", "Admin Dakar Tech", "DK-00000", Role.ADMIN);
        userRepository.save(admin);

        // 2. Créer les Clients de démonstration
        User moussa = new User("moussa", "password", "Moussa DIOP", "DK-10023", Role.CLIENT);
        moussa.setBalance(500000.0);
        userRepository.save(moussa);

        User fatou = new User("fatou", "password", "Fatou NDIAYE", "DK-10045", Role.CLIENT);
        fatou.setBalance(350000.0);
        userRepository.save(fatou);

        User ibrahima = new User("ibrahima", "password", "Ibrahima SOW", "DK-10067", Role.CLIENT);
        ibrahima.setBalance(20000.0);
        userRepository.save(ibrahima);

        // 3. Charger l'historique et les prêts pour simuler les différents scores

        // --- CAS 1 : Moussa (Score Excellent)
        // Moussa a eu un prêt de 200 000 FCFA remboursé à temps
        Loan loanMoussa = new Loan(moussa, 200000.0, "Achat matériel informatique", 2);
        loanMoussa.setStatus(LoanStatus.TERMINE);
        loanMoussa.setAmountRemaining(0.0);
        loanMoussa.setCreatedAt(LocalDateTime.now().minusMonths(3));
        loanMoussa = loanRepository.save(loanMoussa);

        LoanInstallment instM1 = new LoanInstallment(loanMoussa, LocalDate.now().minusMonths(2), 105000.0);
        instM1.setStatus(InstallmentStatus.PAYE);
        instM1.setPaidAmount(105000.0);
        instM1.setPaidAt(LocalDateTime.now().minusMonths(2).minusDays(2)); // Payé en avance
        installmentRepository.save(instM1);

        LoanInstallment instM2 = new LoanInstallment(loanMoussa, LocalDate.now().minusMonths(1), 105000.0);
        instM2.setStatus(InstallmentStatus.PAYE);
        instM2.setPaidAmount(105000.0);
        instM2.setPaidAt(LocalDateTime.now().minusMonths(1)); // Payé le jour J
        installmentRepository.save(instM2);

        loanMoussa.getInstallments().add(instM1);
        loanMoussa.getInstallments().add(instM2);
        loanRepository.save(loanMoussa);

        // Transactions de Moussa
        transactionRepository.save(new Transaction(null, moussa, 200000.0, TransactionType.PREST));
        transactionRepository.save(new Transaction(moussa, null, 105000.0, TransactionType.REMBOURSEMENT));
        transactionRepository.save(new Transaction(moussa, null, 105000.0, TransactionType.REMBOURSEMENT));
        // Un virement sortant vers Fatou
        transactionRepository.save(new Transaction(moussa, fatou, 50000.0, TransactionType.VIREMENT));
        moussa.setBalance(moussa.getBalance() - 50000.0);
        fatou.setBalance(fatou.getBalance() + 50000.0);
        userRepository.save(moussa);
        userRepository.save(fatou);

        // --- CAS 2 : Fatou (Score Bon)
        // Fatou a un prêt en cours de 150 000 FCFA avec une échéance payée à temps et une en attente
        Loan loanFatou = new Loan(fatou, 150000.0, "Besoin de fonds de roulement", 3);
        loanFatou.setStatus(LoanStatus.VALIDE);
        loanFatou.setAmountRemaining(105000.0); // 150000 * 1.05 = 157500 -> 1 payée, reste 2 (105000 FCFA)
        loanFatou.setCreatedAt(LocalDateTime.now().minusMonths(1));
        loanFatou = loanRepository.save(loanFatou);

        LoanInstallment instF1 = new LoanInstallment(loanFatou, LocalDate.now().minusDays(15), 52500.0);
        instF1.setStatus(InstallmentStatus.PAYE);
        instF1.setPaidAmount(52500.0);
        instF1.setPaidAt(LocalDateTime.now().minusDays(15)); // Payé à temps
        installmentRepository.save(instF1);

        LoanInstallment instF2 = new LoanInstallment(loanFatou, LocalDate.now().plusMonths(1), 52500.0);
        installmentRepository.save(instF2);

        LoanInstallment instF3 = new LoanInstallment(loanFatou, LocalDate.now().plusMonths(2), 52500.0);
        installmentRepository.save(instF3);

        loanFatou.getInstallments().add(instF1);
        loanFatou.getInstallments().add(instF2);
        loanFatou.getInstallments().add(instF3);
        loanRepository.save(loanFatou);

        transactionRepository.save(new Transaction(null, fatou, 150000.0, TransactionType.PREST));
        transactionRepository.save(new Transaction(fatou, null, 52500.0, TransactionType.REMBOURSEMENT));

        // --- CAS 3 : Ibrahima (Score Mauvais Payeur)
        // Ibrahima a un prêt de 100 000 FCFA avec 2 échéances non payées qui sont en retard
        Loan loanIbrahima = new Loan(ibrahima, 100000.0, "Prêt personnel d'urgence", 2);
        loanIbrahima.setStatus(LoanStatus.RETARD_DE_PAIEMENT);
        loanIbrahima.setAmountRemaining(105000.0);
        loanIbrahima.setCreatedAt(LocalDateTime.now().minusMonths(2).minusDays(10));
        loanIbrahima = loanRepository.save(loanIbrahima);

        // Échéance 1 : Due il y a 1 mois et 10 jours
        LoanInstallment instI1 = new LoanInstallment(loanIbrahima, LocalDate.now().minusMonths(1).minusDays(10), 52500.0);
        instI1.setStatus(InstallmentStatus.RETARD_DE_PAIEMENT);
        installmentRepository.save(instI1);

        // Échéance 2 : Due il y a 10 jours
        LoanInstallment instI2 = new LoanInstallment(loanIbrahima, LocalDate.now().minusDays(10), 52500.0);
        instI2.setStatus(InstallmentStatus.RETARD_DE_PAIEMENT);
        installmentRepository.save(instI2);

        loanIbrahima.getInstallments().add(instI1);
        loanIbrahima.getInstallments().add(instI2);
        loanRepository.save(loanIbrahima);

        transactionRepository.save(new Transaction(null, ibrahima, 100000.0, TransactionType.PREST));

        // --- CAS 4 : Prêt en attente pour démonstration de validation
        // Ibrahima a aussi soumis une autre demande (qui sera rejetée car mauvais payeur, ou qu'on peut étudier)
        // Créons plutôt une demande en attente pour Moussa
        Loan pendingMoussa = new Loan(moussa, 300000.0, "Financement extension boutique", 6);
        pendingMoussa.setStatus(LoanStatus.EN_ATTENTE);
        loanRepository.save(pendingMoussa);

        // 4. Calculer et sauvegarder initialement les scores de solvabilité de chacun
        creditScoringService.calculateAndUpdateScore(moussa);
        creditScoringService.calculateAndUpdateScore(fatou);
        creditScoringService.calculateAndUpdateScore(ibrahima);

        System.out.println("=== INITIALISATION TERMINÉE AVEC SUCCÈS ===");
    }
}
