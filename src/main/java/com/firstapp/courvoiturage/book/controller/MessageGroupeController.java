package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.DTO.MessageGroupeCreateDto;
import com.firstapp.courvoiturage.book.service.MessageGroupeService;
import com.firstapp.courvoiturage.book.service.UtilisateurCourantService;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/messages-groupe")
@CrossOrigin(origins = "http://localhost:4200")
@RequiredArgsConstructor
public class MessageGroupeController {

    private final MessageGroupeService messageGroupeService;
    private final UtilisateurCourantService utilisateurCourant;

    @PostMapping
    public ResponseEntity<?> envoyerMessage(@Valid @RequestBody MessageGroupeCreateDto dto) {
        // 🔒 L'auteur doit être l'utilisateur connecté (JWT)
        if (dto.getAuteurId() == null || !dto.getAuteurId().equals(utilisateurCourant.get().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé.");
        }
        try {
            return ResponseEntity.ok(messageGroupeService.envoyerMessage(dto));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/groupe/{groupeId}")
    public ResponseEntity<?> getMessagesDuGroupe(@PathVariable Long groupeId) {
        try {
            // 🔒 Seuls les membres (et l'admin) du groupe peuvent lire la discussion
            return ResponseEntity.ok(messageGroupeService.getMessagesDuGroupePourMembre(groupeId, utilisateurCourant.get().getId()));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
}