package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.service.DemandeTrajetService;
import com.firstapp.courvoiturage.book.service.UtilisateurCourantService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/demandes-trajet")
@RequiredArgsConstructor
public class DemandeTrajetController {

    private final DemandeTrajetService demandeService;
    private final UtilisateurCourantService utilisateurCourant;

    @Data
    public static class DemandeRequete {
        private String villeDepart;
        private String villeArrivee;
        private LocalDate date;
        private String moment;
        private Integer nombrePlaces;
        private String message;
    }

    /** Demandes ouvertes (pour les conducteurs). */
    @GetMapping
    public Object ouvertes(@RequestParam(required = false) String depart, @RequestParam(required = false) String arrivee) {
        return demandeService.ouvertes(utilisateurCourant.get().getId(), depart, arrivee);
    }

    @GetMapping("/mes")
    public Object mes() {
        return demandeService.mesDemandes(utilisateurCourant.get().getId());
    }

    @PostMapping
    public ResponseEntity<?> creer(@RequestBody DemandeRequete r) {
        try {
            return ResponseEntity.ok(demandeService.creer(utilisateurCourant.get(), r.getVilleDepart(), r.getVilleArrivee(),
                    r.getDate(), r.getMoment(), r.getNombrePlaces(), r.getMessage()));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> supprimer(@PathVariable Long id) {
        demandeService.supprimer(utilisateurCourant.get().getId(), id);
        return ResponseEntity.ok(Map.of("ok", true));
    }
}
