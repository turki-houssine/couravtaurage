package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.DTO.AvisCreateDto;
import com.firstapp.courvoiturage.book.DTO.AvisDto;
import com.firstapp.courvoiturage.book.DTO.AvisTrajetDto;
import com.firstapp.courvoiturage.book.DTO.AvisUpdateDto;
import com.firstapp.courvoiturage.book.service.AvisService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/avis")
@CrossOrigin(origins = "http://localhost:4200")
@RequiredArgsConstructor
public class AvisController {

    private final AvisService avisService;

    @PostMapping
    public ResponseEntity<?> creerAvis(@Valid @RequestBody AvisCreateDto dto) {
        try {
            return ResponseEntity.ok(avisService.creerAvis(dto));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    // ⭐ Moyennes ponctualité / conduite / propreté d'un conducteur
    @GetMapping("/criteres/{conducteurId}")
    public java.util.Map<String, Object> criteres(@PathVariable Long conducteurId) {
        return avisService.getCriteresConducteur(conducteurId);
    }

    @GetMapping("/utilisateur/{id}")
    public List<AvisDto> getAvisRecus(@PathVariable Long id) {
        return avisService.getAvisRecus(id);
    }
    @PutMapping("/{id}")
    public ResponseEntity<?> modifierAvis(@PathVariable Long id, @Valid @RequestBody AvisUpdateDto dto) {
        try {
            return ResponseEntity.ok(avisService.modifierAvis(id, dto));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }
    @GetMapping("/trajet/{trajetId}")
    public List<AvisTrajetDto> avisDuTrajet(@PathVariable Long trajetId) {
        return avisService.getAvisPassagersDuTrajet(trajetId);
    }
}