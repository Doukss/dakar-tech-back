package com.wallet.dakar.service;

import com.wallet.dakar.model.Role;
import com.wallet.dakar.model.User;
import com.wallet.dakar.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final CreditScoringService creditScoringService;

    public UserService(UserRepository userRepository, CreditScoringService creditScoringService) {
        this.userRepository = userRepository;
        this.creditScoringService = creditScoringService;
    }

    public Optional<User> findByUsername(String username) {
        return userRepository.findByUsername(username);
    }

    public Optional<User> findByAccountNumber(String accountNumber) {
        return userRepository.findByAccountNumber(accountNumber);
    }

    @Transactional(readOnly = true)
    public List<User> findAllUsersWithUpdatedScores() {
        List<User> users = userRepository.findAll();
        // Recalculer le score pour chaque client avant de l'afficher à l'admin
        for (User user : users) {
            if (user.getRole() == Role.CLIENT) {
                creditScoringService.calculateAndUpdateScore(user);
            }
        }
        return users;
    }

    @Transactional
    public User login(String username, String password) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Identifiants incorrects"));

        if (user.isSuspended()) {
            throw new IllegalStateException("Votre compte est suspendu. Contactez l'administrateur.");
        }

        if (!user.getPassword().equals(password)) { // Mot de passe en clair pour la démo
            throw new IllegalArgumentException("Identifiants incorrects");
        }

        // Recalculer le score lors de la connexion
        if (user.getRole() == Role.CLIENT) {
            creditScoringService.calculateAndUpdateScore(user);
        }

        return user;
    }

    @Transactional
    public User toggleSuspension(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Utilisateur non trouvé"));

        if (user.getRole() == Role.ADMIN) {
            throw new IllegalArgumentException("Impossible de suspendre un administrateur");
        }

        user.setSuspended(!user.isSuspended());
        return userRepository.save(user);
    }

    @Transactional
    public User save(User user) {
        return userRepository.save(user);
    }
}
