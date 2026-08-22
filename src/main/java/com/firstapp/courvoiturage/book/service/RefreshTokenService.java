package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.entity.RefreshToken;
import com.firstapp.courvoiturage.book.entity.Utilisateur;
import com.firstapp.courvoiturage.book.exeception.TokenRefreshException;
import com.firstapp.courvoiturage.book.repository.RefreshTokenRepository;
import com.firstapp.courvoiturage.book.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final UtilisateurRepository utilisateurRepository;

    @Value("${jwt.refresh-expiration-ms}")
    private long refreshExpirationMs;

    // Crée (ou remplace) le refresh token d'un utilisateur — un seul refresh token actif par user
    public RefreshToken creerRefreshToken(Long utilisateurId) {
        Utilisateur user = utilisateurRepository.findById(utilisateurId)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));

        // Supprime l'ancien refresh token s'il existe (un seul appareil connecté à la fois)
        refreshTokenRepository.findByUtilisateur(user)
                .ifPresent(refreshTokenRepository::delete);

        RefreshToken refreshToken = RefreshToken.builder()
                .utilisateur(user)
                .token(UUID.randomUUID().toString())
                .dateExpiration(Instant.now().plusMillis(refreshExpirationMs))
                .build();

        return refreshTokenRepository.save(refreshToken);
    }

    public Optional<RefreshToken> findByToken(String token) {
        return refreshTokenRepository.findByToken(token);
    }

    // Vérifie que le refresh token n'est pas expiré. S'il l'est, on le supprime et on force une reconnexion.
    public RefreshToken verifierExpiration(RefreshToken token) {
        if (token.getDateExpiration().isBefore(Instant.now())) {
            refreshTokenRepository.delete(token);
            throw new TokenRefreshException(
                    "Votre session a expiré. Veuillez vous reconnecter.");
        }
        return token;
    }

    public void supprimerParUtilisateur(Utilisateur utilisateur) {
        refreshTokenRepository.deleteByUtilisateur(utilisateur);
    }
}