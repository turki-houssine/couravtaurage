package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.DTO.VehiculeDto;
import com.firstapp.courvoiturage.book.service.FileStorageService;
import com.firstapp.courvoiturage.book.service.VehiculeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/vehicules")
@RequiredArgsConstructor
@CrossOrigin(origins = "http://localhost:4200")
public class VehiculeController {

    private final VehiculeService vehiculeService;
    private final FileStorageService fileStorageService;

    // GET vehicule by id (déjà existant)
    @GetMapping("/{id}")
    public ResponseEntity<VehiculeDto> getVehiculeById(@PathVariable Long id) throws Exception {
        VehiculeDto vehiculeDto = vehiculeService.getvehiculebyid(id);
        return ResponseEntity.ok(vehiculeDto);
    }

    // 👇 NOUVEAU — GET vehicule(s) par utilisateur
    @GetMapping("/utilisateur/{utilisateurId}")
    public ResponseEntity<List<VehiculeDto>> getVehiculesByUtilisateur(@PathVariable Long utilisateurId) {
        List<VehiculeDto> vehicules = vehiculeService.getVehiculesByUtilisateurId(utilisateurId);
        return ResponseEntity.ok(vehicules);
    }
    @PostMapping
    public ResponseEntity<?> creerVehicule(@RequestBody VehiculeDto dto) {
        try {
            VehiculeDto cree = vehiculeService.creerVehicule(dto);
            return ResponseEntity.ok(cree);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }
    @PutMapping("/{id}")
    public ResponseEntity<?> modifierVehicule(@PathVariable Long id, @RequestBody VehiculeDto dto) {
        try {
            VehiculeDto modifie = vehiculeService.modifierVehicule(id, dto);
            return ResponseEntity.ok(modifie);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }
    // 👇 NOUVEAU — DELETE supprimer un véhicule
    @DeleteMapping("/{id}")
    public ResponseEntity<?> supprimerVehicule(@PathVariable Long id) {
        try {
            vehiculeService.supprimerVehicule(id);
            return ResponseEntity.ok().build();
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }

    }

    // 🆕 Upload de la photo du véhicule
    @PostMapping("/{id}/photo")
    public ResponseEntity<?> uploaderPhotoVehicule(@PathVariable Long id, @RequestParam("photo") MultipartFile photo) {
        try {
            VehiculeDto vehicule = vehiculeService.getvehiculebyid(id);

            if (vehicule.getPhotoUrl() != null) {
                fileStorageService.supprimerAncienneFhoto(vehicule.getPhotoUrl());
            }

            String nouvelleUrl = fileStorageService.sauvegarderPhoto(photo);

            VehiculeDto updateDto = new VehiculeDto();
            updateDto.setPhotoUrl(nouvelleUrl);
            vehiculeService.modifierPhotoUniquement(id, nouvelleUrl); // 👈 méthode dédiée, voir ci-dessous

            return ResponseEntity.ok(Map.of("photoUrl", nouvelleUrl));
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.badRequest().body(new ErrorResponse("Erreur lors de l'upload : " + e.getMessage()));
        }
    }
}