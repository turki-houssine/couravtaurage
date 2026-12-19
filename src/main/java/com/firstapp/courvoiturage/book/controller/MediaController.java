package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.DTO.MediaMessageCreateDto;
import com.firstapp.courvoiturage.book.service.CloudinaryService;
import com.firstapp.courvoiturage.book.service.MessageGroupeService;
import com.firstapp.courvoiturage.book.service.MessageService;
import com.firstapp.courvoiturage.book.service.UtilisateurCourantService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Photos et vidéos dans la messagerie (Cloudinary).
 * Toutes ces routes demandent un JWT (anyRequest().authenticated()).
 */
@RestController
@RequiredArgsConstructor
public class MediaController {

    private final CloudinaryService cloudinaryService;
    private final MessageService messageService;
    private final MessageGroupeService messageGroupeService;
    private final UtilisateurCourantService utilisateurCourant;

    // 1) Signature pour envoyer un fichier directement à Cloudinary
    @GetMapping("/api/media/signature")
    public ResponseEntity<?> signature() {
        utilisateurCourant.get(); // vérifie juste que l'appelant est connecté
        try {
            return ResponseEntity.ok(cloudinaryService.genererSignatureUpload());
        } catch (IllegalStateException e) {
            return ResponseEntity.status(503).body(Map.of("message", e.getMessage()));
        }
    }

    // 2a) Message photo / vidéo dans une conversation privée
    @PostMapping("/api/messages/media")
    public ResponseEntity<?> envoyerMedia(@RequestBody MediaMessageCreateDto dto) {
        try {
            Long moi = utilisateurCourant.get().getId();
            return ResponseEntity.ok(messageService.envoyerMessageMedia(moi, dto));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    // 2b) Message photo / vidéo dans un groupe
    @PostMapping("/api/messages/groupe/media")
    public ResponseEntity<?> envoyerMediaGroupe(@RequestBody MediaMessageCreateDto dto) {
        try {
            Long moi = utilisateurCourant.get().getId();
            return ResponseEntity.ok(messageGroupeService.envoyerMessageMedia(moi, dto));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
}
