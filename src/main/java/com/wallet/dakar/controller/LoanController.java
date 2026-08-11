package com.wallet.dakar.controller;

import com.wallet.dakar.model.Loan;
import com.wallet.dakar.model.LoanInstallment;
import com.wallet.dakar.model.User;
import com.wallet.dakar.repository.UserRepository;
import com.wallet.dakar.service.LoanService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/loans")
@CrossOrigin(origins = "*")
public class LoanController {

    private final LoanService loanService;
    private final UserRepository userRepository;

    public LoanController(LoanService loanService, UserRepository userRepository) {
        this.loanService = loanService;
        this.userRepository = userRepository;
    }

    @PostMapping("/request")
    public ResponseEntity<?> requestLoan(@RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
                                         @RequestParam(value = "userId", required = false) Long queryUserId,
                                         @RequestBody Map<String, Object> request) {
        Long userId = headerUserId != null ? headerUserId : queryUserId;
        if (userId == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "L'identifiant utilisateur est requis."));
        }

        Optional<User> userOpt = userRepository.findById(userId);
        if (userOpt.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Client introuvable."));
        }

        Object amountObj = request.get("amountRequested");
        Object durationObj = request.get("durationMonths");
        String reason = (String) request.get("reason");

        if (amountObj == null || durationObj == null || reason == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Montant, durée et motif sont requis."));
        }

        Double amountRequested;
        Integer durationMonths;
        try {
            amountRequested = Double.valueOf(amountObj.toString());
            durationMonths = Integer.valueOf(durationObj.toString());
        } catch (NumberFormatException e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Montant et durée doivent être des nombres valides."));
        }

        try {
            Loan loan = loanService.requestLoan(userOpt.get(), amountRequested, durationMonths, reason);
            return ResponseEntity.ok(loan);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("message", "Erreur lors de la soumission du prêt."));
        }
    }

    @GetMapping("/my")
    public ResponseEntity<?> getMyLoans(@RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
                                        @RequestParam(value = "userId", required = false) Long queryUserId) {
        Long userId = headerUserId != null ? headerUserId : queryUserId;
        if (userId == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "L'identifiant utilisateur est requis."));
        }

        Optional<User> userOpt = userRepository.findById(userId);
        if (userOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        List<Loan> loans = loanService.getClientLoans(userOpt.get());
        return ResponseEntity.ok(loans);
    }

    @PostMapping("/repay/installment/{id}")
    public ResponseEntity<?> repayInstallment(@PathVariable("id") Long installmentId,
                                              @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
                                              @RequestParam(value = "userId", required = false) Long queryUserId) {
        Long userId = headerUserId != null ? headerUserId : queryUserId;
        if (userId == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "L'identifiant utilisateur est requis."));
        }

        Optional<User> userOpt = userRepository.findById(userId);
        if (userOpt.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Client introuvable."));
        }

        try {
            LoanInstallment paidInst = loanService.repayInstallment(installmentId, userOpt.get());
            return ResponseEntity.ok(paidInst);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("message", "Erreur lors du remboursement de l'échéance."));
        }
    }

    @PostMapping("/repay/total/{loanId}")
    public ResponseEntity<?> repayTotal(@PathVariable("loanId") Long loanId,
                                        @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
                                        @RequestParam(value = "userId", required = false) Long queryUserId) {
        Long userId = headerUserId != null ? headerUserId : queryUserId;
        if (userId == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "L'identifiant utilisateur est requis."));
        }

        Optional<User> userOpt = userRepository.findById(userId);
        if (userOpt.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Client introuvable."));
        }

        try {
            Loan repaidLoan = loanService.repayTotalLoan(loanId, userOpt.get());
            return ResponseEntity.ok(repaidLoan);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("message", "Erreur lors du remboursement total."));
        }
    }
}
