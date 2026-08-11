package com.wallet.dakar.controller;

import com.wallet.dakar.model.Loan;
import com.wallet.dakar.model.Role;
import com.wallet.dakar.model.User;
import com.wallet.dakar.service.LoanService;
import com.wallet.dakar.service.TransactionService;
import com.wallet.dakar.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@CrossOrigin(origins = "*")
public class AdminController {

    private final UserService userService;
    private final LoanService loanService;
    private final TransactionService transactionService;

    public AdminController(UserService userService, LoanService loanService, TransactionService transactionService) {
        this.userService = userService;
        this.loanService = loanService;
        this.transactionService = transactionService;
    }

    @GetMapping("/stats")
    public ResponseEntity<?> getStats() {
        try {
            List<User> allUsers = userService.findAllUsersWithUpdatedScores();
            
            // Nombre total d'utilisateurs actifs (clients non suspendus + admins)
            long activeUsersCount = allUsers.stream()
                    .filter(u -> !u.isSuspended())
                    .count();

            // Volume financier total échangé
            Double totalVolume = transactionService.getTotalVolumeTransacted();

            // Nombre de prêts actuellement en situation de retard de paiement
            long lateLoansCount = loanService.getLateLoansCount();

            return ResponseEntity.ok(Map.of(
                    "activeUsersCount", activeUsersCount,
                    "totalVolumeTransacted", totalVolume,
                    "lateLoansCount", lateLoansCount
            ));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("message", "Erreur lors du calcul des statistiques."));
        }
    }

    @GetMapping("/loans/pending")
    public ResponseEntity<?> getPendingLoans() {
        try {
            List<Loan> pending = loanService.getPendingLoans();
            return ResponseEntity.ok(pending);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("message", "Erreur lors de la récupération des prêts en attente."));
        }
    }

    @PostMapping("/loans/{id}/approve")
    public ResponseEntity<?> approveLoan(@PathVariable("id") Long loanId) {
        try {
            Loan approved = loanService.approveLoan(loanId);
            return ResponseEntity.ok(approved);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("message", "Erreur lors de l'approbation du prêt."));
        }
    }

    @PostMapping("/loans/{id}/reject")
    public ResponseEntity<?> rejectLoan(@PathVariable("id") Long loanId) {
        try {
            Loan rejected = loanService.rejectLoan(loanId);
            return ResponseEntity.ok(rejected);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("message", "Erreur lors du rejet du prêt."));
        }
    }

    @GetMapping("/users")
    public ResponseEntity<?> getAllUsers() {
        try {
            List<User> users = userService.findAllUsersWithUpdatedScores();
            return ResponseEntity.ok(users);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("message", "Erreur lors du chargement des utilisateurs."));
        }
    }

    @PostMapping("/users/{id}/toggle-status")
    public ResponseEntity<?> toggleUserStatus(@PathVariable("id") Long userId) {
        try {
            User updatedUser = userService.toggleSuspension(userId);
            return ResponseEntity.ok(updatedUser);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("message", "Erreur lors du changement de statut de l'utilisateur."));
        }
    }
}
