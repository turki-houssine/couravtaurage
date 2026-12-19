package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.DTO.PositionDto;
import com.firstapp.courvoiturage.book.service.SuiviTrajetService;
import com.firstapp.courvoiturage.book.service.UtilisateurCourantService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.function.Supplier;

/**
 * Suivi du conducteur en direct.
 *  /api/suivi/{trajetId}/...  : JWT obligatoire (conducteur ou passager confirmé)
 *  /api/suivi/public/{jeton}  : lien envoyé à un proche, sans compte
 */
@RestController
@RequestMapping("/api/suivi")
@RequiredArgsConstructor
public class SuiviTrajetController {

    private final SuiviTrajetService suiviService;
    private final UtilisateurCourantService utilisateurCourant;

    @PostMapping("/{trajetId}/demarrer")
    public ResponseEntity<?> demarrer(@PathVariable Long trajetId) {
        return executer(() -> suiviService.demarrer(utilisateurCourant.get(), trajetId));
    }

    @PostMapping("/{trajetId}/position")
    public ResponseEntity<?> position(@PathVariable Long trajetId, @RequestBody PositionDto position) {
        return executer(() -> {
            suiviService.recevoirPosition(utilisateurCourant.get(), trajetId, position);
            return Map.of("ok", true);
        });
    }

    @PostMapping("/{trajetId}/arrive")
    public ResponseEntity<?> arrive(@PathVariable Long trajetId) {
        return executer(() -> suiviService.arriveAuRendezVous(utilisateurCourant.get(), trajetId));
    }

    @PostMapping("/{trajetId}/terminer")
    public ResponseEntity<?> terminer(@PathVariable Long trajetId) {
        return executer(() -> {
            suiviService.terminer(utilisateurCourant.get(), trajetId);
            return Map.of("ok", true);
        });
    }

    @GetMapping("/{trajetId}")
    public ResponseEntity<?> etat(@PathVariable Long trajetId) {
        return executer(() -> suiviService.etat(utilisateurCourant.get(), trajetId));
    }

    @PostMapping("/{trajetId}/partage")
    public ResponseEntity<?> partage(@PathVariable Long trajetId) {
        return executer(() -> suiviService.creerLienPartage(utilisateurCourant.get(), trajetId));
    }

    // Public : le proche n'a pas de compte
    @GetMapping("/public/{jeton}")
    public ResponseEntity<?> etatPublic(@PathVariable String jeton) {
        try {
            return ResponseEntity.ok(suiviService.etatPublic(jeton));
        } catch (RuntimeException e) {
            return ResponseEntity.status(404).body(Map.of("message", e.getMessage()));
        }
    }

    private ResponseEntity<?> executer(Supplier<Object> action) {
        try {
            return ResponseEntity.ok(action.get());
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
}
