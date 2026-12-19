package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.entity.AbonnementPush;
import com.firstapp.courvoiturage.book.entity.Utilisateur;
import com.firstapp.courvoiturage.book.repository.AbonnementPushRepository;
import com.firstapp.courvoiturage.book.service.UtilisateurCourantService;
import com.firstapp.courvoiturage.book.service.WebPushService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

/** Abonnement aux notifications push (le navigateur envoie son "endpoint" et ses clés). */
@RestController
@RequestMapping("/api/push")
@RequiredArgsConstructor
public class PushController {

    private final WebPushService webPushService;
    private final AbonnementPushRepository abonnementRepository;
    private final UtilisateurCourantService utilisateurCourant;

    @Data
    public static class AbonnementRequete {
        private String endpoint;
        private Map<String, String> keys; // p256dh + auth
    }

    // Public : le navigateur en a besoin pour s'abonner
    @GetMapping("/cle-publique")
    public Map<String, String> clePublique() {
        return Map.of("cle", webPushService.clePublique());
    }

    @PostMapping("/abonnement")
    public ResponseEntity<?> abonner(@RequestBody AbonnementRequete r) {
        Utilisateur moi = utilisateurCourant.get();
        if (r.getEndpoint() == null || !r.getEndpoint().startsWith("https://") || r.getKeys() == null
                || r.getKeys().get("p256dh") == null || r.getKeys().get("auth") == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Abonnement invalide."));
        }
        AbonnementPush a = abonnementRepository.findByEndpoint(r.getEndpoint()).orElseGet(AbonnementPush::new);
        a.setUtilisateur(moi);
        a.setEndpoint(r.getEndpoint());
        a.setP256dh(r.getKeys().get("p256dh"));
        a.setAuth(r.getKeys().get("auth"));
        if (a.getDateCreation() == null) a.setDateCreation(LocalDateTime.now());
        abonnementRepository.save(a);
        return ResponseEntity.ok(Map.of("ok", true));
    }

    @DeleteMapping("/abonnement")
    public ResponseEntity<?> desabonner(@RequestParam String endpoint) {
        Long moi = utilisateurCourant.get().getId();
        abonnementRepository.findByEndpoint(endpoint)
                .filter(a -> a.getUtilisateur().getId().equals(moi))
                .ifPresent(abonnementRepository::delete);
        return ResponseEntity.ok(Map.of("ok", true));
    }

    // Petit test : « Envoyer une notification d'essai » (à moi seulement)
    @PostMapping("/test")
    public ResponseEntity<?> test() {
        webPushService.envoyer(utilisateurCourant.get().getId(), "Courvoiturage 🚗",
                "Les notifications fonctionnent ! 🎉", "/home");
        return ResponseEntity.ok(Map.of("ok", true));
    }
}
