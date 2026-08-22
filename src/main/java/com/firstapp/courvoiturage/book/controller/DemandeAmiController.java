package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.DTO.DemandeAmiRequest;
import com.firstapp.courvoiturage.book.entity.DemandeAmi;
import com.firstapp.courvoiturage.book.service.DemandeAmiService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/demandes-amis")
@CrossOrigin(origins = "http://localhost:4200")
@RequiredArgsConstructor
public class DemandeAmiController {


    private final DemandeAmiService demandeAmiService;

    @PostMapping
    public ResponseEntity<?> envoyerDemande(@RequestBody DemandeAmiRequest request) {
        try {
            DemandeAmi nouvelleDemande = demandeAmiService.envoyer(
                    request.getExpediteurId(),
                    request.getDestinataireId()
            );
            return ResponseEntity.ok(nouvelleDemande);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @GetMapping("/recues/{utilisateurId}")
    public List<DemandeAmi> demandesRecues(@PathVariable Long utilisateurId) {
        return demandeAmiService.getDemandesRecues(utilisateurId);
    }

    @PutMapping("/{id}/repondre")
    public ResponseEntity<?> repondre(@PathVariable Long id, @RequestParam boolean accepter) {
        try {
            return ResponseEntity.ok(demandeAmiService.repondre(id, accepter));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }
    @DeleteMapping("/amitie/{userId1}/{userId2}")
    public ResponseEntity<?> supprimerAmitie(
            @PathVariable Long userId1,
            @PathVariable Long userId2) {
        try {
            demandeAmiService.supprimerAmitie(userId1, userId2);
            return ResponseEntity.ok().build();
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }
    @GetMapping("/envoyees/{utilisateurId}")
    public List<DemandeAmi> demandesEnvoyees(@PathVariable Long utilisateurId) {
        return demandeAmiService.getDemandesEnvoyees(utilisateurId);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> supprimerDemande(@PathVariable Long id) {
        try {
            demandeAmiService.supprimerDemande(id);
            return ResponseEntity.ok().build();
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }
}


