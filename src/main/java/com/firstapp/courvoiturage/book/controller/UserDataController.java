package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.DTO.UserDataExportDto;
import com.firstapp.courvoiturage.book.service.UserDataService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/user")
@CrossOrigin(origins = "http://localhost:4200")
@RequiredArgsConstructor
public class UserDataController {

    private final UserDataService userDataService;

    @GetMapping("/mes-donnees")
    public ResponseEntity<?> getMesDonnees(Authentication auth) {
        try {
            UserDataExportDto data = userDataService.getAllUserData(auth.getName());
            return ResponseEntity.ok(data);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/export")
    public ResponseEntity<UserDataExportDto> exporterDonnees(Authentication auth) {
        UserDataExportDto data = userDataService.getAllUserData(auth.getName());

        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(
                ContentDisposition.attachment().filename("mes-donnees-courvoiturage.json").build()
        );

        return ResponseEntity.ok().headers(headers).body(data);
    }

    @PostMapping("/supprimer-compte")
    public ResponseEntity<?> supprimerCompte(Authentication auth) {
        try {
            userDataService.desactiverCompte(auth.getName());
            return ResponseEntity.ok(Map.of("message", "Compte désactivé avec succès."));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
}