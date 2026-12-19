package com.firstapp.courvoiturage.book.service;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Mots de passe chiffrés avec BCrypt (on ne garde jamais le mot de passe en clair).
 * Les anciens comptes (mot de passe encore en clair dans la base) sont convertis
 * automatiquement à leur prochaine connexion réussie.
 */
@Service
public class MotDePasseService {

    private final BCryptPasswordEncoder encodeur = new BCryptPasswordEncoder();

    public String hacher(String motDePasse) {
        return motDePasse == null ? null : encodeur.encode(motDePasse);
    }

    public boolean estHache(String stocke) {
        return stocke != null && (stocke.startsWith("$2a$") || stocke.startsWith("$2b$") || stocke.startsWith("$2y$"));
    }

    /** Compare le mot de passe saisi avec celui de la base (chiffré, ou ancien en clair). */
    public boolean correspond(String saisi, String stocke) {
        if (saisi == null || stocke == null) return false;
        if (estHache(stocke)) return encodeur.matches(saisi, stocke);
        return stocke.equals(saisi); // ancien compte : sera converti juste après la connexion
    }
}
