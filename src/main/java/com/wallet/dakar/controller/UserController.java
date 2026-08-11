package com.wallet.dakar.controller;

import com.wallet.dakar.model.User;
import com.wallet.dakar.repository.UserRepository;
import com.wallet.dakar.service.CreditScoringService;
import com.wallet.dakar.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/users")
@CrossOrigin(origins = "*")
public class UserController {

    private final UserService userService;
    private final UserRepository userRepository;
    private final CreditScoringService creditScoringService;

    public UserController(UserService userService, UserRepository userRepository, CreditScoringService creditScoringService) {
        this.userService = userService;
        this.userRepository = userRepository;
        this.creditScoringService = creditScoringService;
    }

    @GetMapping("/profile")
    public ResponseEntity<?> getProfile(@RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
                                        @RequestParam(value = "userId", required = false) Long queryUserId) {
        Long userId = headerUserId != null ? headerUserId : queryUserId;
        if (userId == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "L'identifiant de l'utilisateur est requis (en en-tête ou paramètre)."));
        }

        Optional<User> userOpt = userRepository.findById(userId);
        if (userOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        User user = userOpt.get();
        // Recalculer le score de solvabilité à chaque fois que le profil est consulté
        if (user.getRole() == com.wallet.dakar.model.Role.CLIENT) {
            creditScoringService.calculateAndUpdateScore(user);
        }

        return ResponseEntity.ok(user);
    }

    @GetMapping("/search")
    public ResponseEntity<?> searchBeneficiary(@RequestParam("accountNumber") String accountNumber) {
        if (accountNumber == null || accountNumber.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Le numéro de compte est requis."));
        }

        Optional<User> userOpt = userService.findByAccountNumber(accountNumber);
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("message", "Aucun compte correspondant à ce numéro n'a été trouvé."));
        }

        User user = userOpt.get();
        if (user.getRole() == com.wallet.dakar.model.Role.ADMIN) {
            return ResponseEntity.status(400).body(Map.of("message", "Impossible de transférer vers un compte administrateur."));
        }

        if (user.isSuspended()) {
            return ResponseEntity.status(400).body(Map.of("message", "Le compte du bénéficiaire est suspendu."));
        }

        return ResponseEntity.ok(Map.of(
                "fullName", user.getFullName(),
                "accountNumber", user.getAccountNumber()
        ));
    }
}
