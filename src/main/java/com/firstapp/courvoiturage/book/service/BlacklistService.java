package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.entity.Blacklist;
import com.firstapp.courvoiturage.book.entity.Utilisateur;
import com.firstapp.courvoiturage.book.repository.BlacklistRepository;
import com.firstapp.courvoiturage.book.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BlacklistService {

    private final BlacklistRepository blacklistRepository;
    private final UtilisateurRepository utilisateurRepository;

    public Blacklist bloquerUtilisateur(Long utilisateurId, Long utilisateurBloqueId) {
        if (utilisateurId.equals(utilisateurBloqueId)) {
            throw new RuntimeException("Vous ne pouvez pas vous bloquer vous-même.");
        }

        if (blacklistRepository.existsByUtilisateurIdAndUtilisateurBloqueId(utilisateurId, utilisateurBloqueId)) {
            throw new RuntimeException("Cet utilisateur est déjà bloqué.");
        }

        Utilisateur utilisateur = utilisateurRepository.findById(utilisateurId)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));
        Utilisateur utilisateurBloque = utilisateurRepository.findById(utilisateurBloqueId)
                .orElseThrow(() -> new RuntimeException("Utilisateur à bloquer introuvable."));

        Blacklist blacklist = new Blacklist();
        blacklist.setUtilisateur(utilisateur);
        blacklist.setUtilisateurBloque(utilisateurBloque);
        blacklist.setDateBlocage(LocalDateTime.now());

        return blacklistRepository.save(blacklist);
    }

    public void debloquerUtilisateur(Long utilisateurId, Long utilisateurBloqueId) {
        if (!blacklistRepository.existsByUtilisateurIdAndUtilisateurBloqueId(utilisateurId, utilisateurBloqueId)) {
            throw new RuntimeException("Cet utilisateur n'est pas dans la liste noire.");
        }
        blacklistRepository.deleteByUtilisateurIdAndUtilisateurBloqueId(utilisateurId, utilisateurBloqueId);
    }

    public boolean estBloque(Long utilisateurId, Long utilisateurBloqueId) {
        return blacklistRepository.existsByUtilisateurIdAndUtilisateurBloqueId(utilisateurId, utilisateurBloqueId);
    }

    /**
     * true si A a bloqué B OU si B a bloqué A.
     * Utile pour couper la communication/notifications dans les deux sens.
     */
    public boolean estBloqueDansUnSens(Long utilisateurA, Long utilisateurB) {
        if (utilisateurA == null || utilisateurB == null) return false;
        return estBloque(utilisateurA, utilisateurB) || estBloque(utilisateurB, utilisateurA);
    }

    public List<Blacklist> getBlacklist(Long utilisateurId) {
        return blacklistRepository.findByUtilisateurIdOrderByDateBlocageDesc(utilisateurId);
    }
}