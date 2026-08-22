package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.DTO.PaiementDto;
import com.firstapp.courvoiturage.book.DTO.PaiementRequestDto;
import com.firstapp.courvoiturage.book.service.PaiementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/paiements")
@RequiredArgsConstructor
@CrossOrigin(origins = "*") // 👈 à restreindre en prod (ex: origins = "http://localhost:4200")
public class PaiementController {

    private final PaiementService paiementService;

    // Créer un paiement (simulation locale — test)
    @PostMapping
    public ResponseEntity<PaiementDto> creerPaiement(@Valid @RequestBody PaiementRequestDto requestDto) {
        PaiementDto dto = paiementService.creerPaiement(requestDto);
        return ResponseEntity.status(HttpStatus.CREATED).body(dto);
    }

    // Récupérer un paiement par id
    @GetMapping("/{id}")
    public ResponseEntity<PaiementDto> getPaiementById(@PathVariable Long id) {
        return ResponseEntity.ok(paiementService.getPaiementById(id));
    }

    // Récupérer tous les paiements d'un utilisateur
    @GetMapping("/utilisateur/{utilisateurId}")
    public ResponseEntity<List<PaiementDto>> getPaiementsByUtilisateur(@PathVariable Long utilisateurId) {
        return ResponseEntity.ok(paiementService.getPaiementsByUtilisateur(utilisateurId));
    }

    // Récupérer tous les paiements (ex: vue admin)
    @GetMapping
    public ResponseEntity<List<PaiementDto>> getAllPaiements() {
        return ResponseEntity.ok(paiementService.getAllPaiements());
    }

    // Rembourser un paiement
    @PutMapping("/{id}/rembourser")
    public ResponseEntity<PaiementDto> rembourserPaiement(@PathVariable Long id) {
        return ResponseEntity.ok(paiementService.rembourserPaiement(id));
    }
}