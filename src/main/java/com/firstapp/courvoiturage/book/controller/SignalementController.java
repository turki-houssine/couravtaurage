package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.service.SignalementService;
import com.firstapp.courvoiturage.book.service.UtilisateurCourantService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/signalements")
@RequiredArgsConstructor
public class SignalementController {

    private final SignalementService signalementService;
    private final UtilisateurCourantService utilisateurCourant;

    @Data
    public static class SignalementRequete {
        private Long utilisateurId;
        private Long trajetId;
        private String motif;
        private String details;
    }

    @Data
    public static class TraitementRequete {
        private String statut;   // TRAITE ou REJETE
        private String noteAdmin;
    }

    /** 🚩 Un utilisateur signale une personne ou un trajet. */
    @PostMapping
    public ResponseEntity<?> signaler(@RequestBody SignalementRequete r) {
        try {
            signalementService.signaler(utilisateurCourant.get(), r.getUtilisateurId(), r.getTrajetId(), r.getMotif(), r.getDetails());
            return ResponseEntity.ok(Map.of("message", "Merci, votre signalement a été envoyé à l'équipe."));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    /** 🛡️ Liste pour l'administration. */
    @GetMapping("/admin")
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasAuthority('SUPER_ADMIN') or hasAuthority('ROLE_SUPER_ADMIN')")
    public Object tous() {
        return signalementService.tous();
    }

    @PutMapping("/admin/{id}")
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasAuthority('SUPER_ADMIN') or hasAuthority('ROLE_SUPER_ADMIN')")
    public ResponseEntity<?> traiter(@PathVariable Long id, @RequestBody TraitementRequete r) {
        try {
            return ResponseEntity.ok(signalementService.traiter(id, r.getStatut(), r.getNoteAdmin()));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
}
