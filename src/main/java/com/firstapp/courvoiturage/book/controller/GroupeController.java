package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.service.GroupeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/groupes")
@CrossOrigin(origins = "http://localhost:4200")
@RequiredArgsConstructor
public class GroupeController {

    private final GroupeService groupeService;

    @GetMapping("/trajet/{trajetId}")
    public ResponseEntity<?> getGroupeByTrajet(@PathVariable Long trajetId) {
        try {
            return ResponseEntity.ok(groupeService.getGroupeByTrajetId(trajetId));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/{groupeId}/membres/{utilisateurId}")
    public ResponseEntity<?> supprimerMembre(
            @PathVariable Long groupeId,
            @PathVariable Long utilisateurId,
            @RequestParam Long adminId
    ) {
        try {
            groupeService.supprimerMembre(groupeId, adminId, utilisateurId);
            return ResponseEntity.ok(Map.of("message", "Membre supprimé du groupe avec succès."));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
    @GetMapping("/utilisateur/{userId}")
    public ResponseEntity<?> getGroupesByUtilisateur(@PathVariable Long userId) {
        return ResponseEntity.ok(groupeService.getGroupesByUtilisateur(userId));
    }
}