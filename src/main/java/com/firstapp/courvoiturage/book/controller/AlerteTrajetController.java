package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.service.AlerteTrajetService;
import com.firstapp.courvoiturage.book.service.UtilisateurCourantService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/alertes")
@RequiredArgsConstructor
public class AlerteTrajetController {

    private final AlerteTrajetService alerteService;
    private final UtilisateurCourantService utilisateurCourant;

    @Data
    public static class AlerteRequete {
        private String villeDepart;
        private String villeArrivee;
        private LocalDate date; // facultatif (format 2026-12-25)
    }

    @GetMapping
    public ResponseEntity<?> mesAlertes() {
        return ResponseEntity.ok(alerteService.mesAlertes(utilisateurCourant.get().getId()));
    }

    @PostMapping
    public ResponseEntity<?> creer(@RequestBody AlerteRequete r) {
        try {
            return ResponseEntity.ok(alerteService.creer(utilisateurCourant.get(), r.getVilleDepart(), r.getVilleArrivee(), r.getDate()));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> supprimer(@PathVariable Long id) {
        alerteService.supprimer(utilisateurCourant.get().getId(), id);
        return ResponseEntity.ok(Map.of("ok", true));
    }
}
