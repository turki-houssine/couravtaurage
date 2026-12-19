package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.DTO.AppelCreateDto;
import com.firstapp.courvoiturage.book.DTO.AppelDto;
import com.firstapp.courvoiturage.book.service.AppelService;
import com.firstapp.courvoiturage.book.service.UtilisateurCourantService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.function.Supplier;

/**
 * Appels vocaux et vidéo entre amis (Agora).
 * L'utilisateur vient toujours du JWT, jamais d'un id envoyé par le navigateur.
 */
@RestController
@RequestMapping("/api/appels")
@RequiredArgsConstructor
public class AppelController {

    private final AppelService appelService;
    private final UtilisateurCourantService utilisateurCourant;

    @PostMapping
    public ResponseEntity<?> demarrer(@RequestBody AppelCreateDto dto) {
        return executer(() -> appelService.demarrer(utilisateurCourant.get(), dto.getDestinataireId(), dto.getType()));
    }

    // 200 + appel si quelqu'un m'appelle, 204 sinon
    @GetMapping("/entrant")
    public ResponseEntity<?> entrant() {
        AppelDto appel = appelService.appelEntrant(utilisateurCourant.get());
        return appel == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(appel);
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> etat(@PathVariable Long id) {
        return executer(() -> appelService.etat(utilisateurCourant.get(), id));
    }

    @PostMapping("/{id}/accepter")
    public ResponseEntity<?> accepter(@PathVariable Long id) {
        return executer(() -> appelService.accepter(utilisateurCourant.get(), id));
    }

    @PostMapping("/{id}/refuser")
    public ResponseEntity<?> refuser(@PathVariable Long id) {
        return executer(() -> appelService.refuser(utilisateurCourant.get(), id));
    }

    @PostMapping("/{id}/terminer")
    public ResponseEntity<?> terminer(@PathVariable Long id) {
        return executer(() -> appelService.terminer(utilisateurCourant.get(), id));
    }

    private ResponseEntity<?> executer(Supplier<AppelDto> action) {
        try {
            return ResponseEntity.ok(action.get());
        } catch (IllegalStateException e) {
            return ResponseEntity.status(503).body(Map.of("message", e.getMessage()));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
}
