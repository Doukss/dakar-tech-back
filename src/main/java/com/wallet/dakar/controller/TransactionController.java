package com.wallet.dakar.controller;

import com.wallet.dakar.model.Transaction;
import com.wallet.dakar.model.User;
import com.wallet.dakar.repository.UserRepository;
import com.wallet.dakar.service.TransactionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/transactions")
@CrossOrigin(origins = "*")
public class TransactionController {

    private final TransactionService transactionService;
    private final UserRepository userRepository;

    public TransactionController(TransactionService transactionService, UserRepository userRepository) {
        this.transactionService = transactionService;
        this.userRepository = userRepository;
    }

    @GetMapping("/my")
    public ResponseEntity<?> getMyTransactions(@RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
                                               @RequestParam(value = "userId", required = false) Long queryUserId) {
        Long userId = headerUserId != null ? headerUserId : queryUserId;
        if (userId == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "L'identifiant de l'utilisateur est requis."));
        }

        Optional<User> userOpt = userRepository.findById(userId);
        if (userOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        List<Transaction> transactions = transactionService.getUserTransactions(userOpt.get());
        return ResponseEntity.ok(transactions);
    }

    @PostMapping("/transfer")
    public ResponseEntity<?> performTransfer(@RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
                                             @RequestParam(value = "userId", required = false) Long queryUserId,
                                             @RequestBody Map<String, Object> request) {
        Long userId = headerUserId != null ? headerUserId : queryUserId;
        if (userId == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "L'identifiant de l'expéditeur est requis."));
        }

        Optional<User> userOpt = userRepository.findById(userId);
        if (userOpt.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Expéditeur introuvable."));
        }

        String receiverAccountNumber = (String) request.get("receiverAccountNumber");
        Object amountObj = request.get("amount");
        
        if (receiverAccountNumber == null || amountObj == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Le compte bénéficiaire et le montant sont requis."));
        }

        Double amount;
        try {
            amount = Double.valueOf(amountObj.toString());
        } catch (NumberFormatException e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Le montant doit être un nombre valide."));
        }

        try {
            Transaction tx = transactionService.performTransfer(userOpt.get(), receiverAccountNumber, amount);
            return ResponseEntity.ok(tx);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("message", "Erreur interne lors du virement."));
        }
    }
}
