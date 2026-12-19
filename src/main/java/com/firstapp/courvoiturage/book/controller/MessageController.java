package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.DTO.ConversationDto;
import com.firstapp.courvoiturage.book.DTO.MessageCreateDto;
import com.firstapp.courvoiturage.book.DTO.MessageDto;
import com.firstapp.courvoiturage.book.DTO.MessageUpdateDto;
import com.firstapp.courvoiturage.book.service.MessageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/messages")
@CrossOrigin(origins = "http://localhost:4200")
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;

    // Envoyer un nouveau message
    @PostMapping
    public ResponseEntity<?> envoyerMessage(@Valid @RequestBody MessageCreateDto dto) {
        try {
            return ResponseEntity.ok(messageService.envoyerMessage(dto));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    // Historique d'une conversation entre 2 utilisateurs (ouvre le chat)
    // Sans "taille" : toute la conversation (ancien comportement).
    // Avec "taille" (ex. 50) : seulement les derniers messages ; "avantId" pour charger les plus anciens.
    @GetMapping("/conversation/{userId1}/{userId2}")
    public List<MessageDto> getConversation(
            @PathVariable Long userId1,
            @PathVariable Long userId2,
            @RequestParam(required = false) Integer taille,
            @RequestParam(required = false) Long avantId
    ) {
        if (taille == null) {
            return messageService.getConversation(userId1, userId2);
        }
        return messageService.getConversationPage(userId1, userId2, taille, avantId);
    }

    // Marque comme lus les messages reçus de "autreId" (quand un message arrive en temps réel)
    @PostMapping("/lus")
    public ResponseEntity<?> marquerLus(@RequestParam Long lecteurId, @RequestParam Long autreId) {
        messageService.marquerCommeLus(lecteurId, autreId);
        return ResponseEntity.ok(Map.of("ok", true));
    }

    // Liste des conversations d'un utilisateur (inbox, comme Messenger)
    @GetMapping("/conversations/{userId}")
    public List<ConversationDto> getConversations(@PathVariable Long userId) {
        return messageService.getConversations(userId);
    }

    // Compteur total de messages non lus (pour badge dans navbar par ex.)
    @GetMapping("/non-lus/{userId}")
    public Map<String, Long> getTotalNonLus(@PathVariable Long userId) {
        return Map.of("total", messageService.getTotalNonLus(userId));
    }
    // Modifier un message existant
    @PutMapping("/{messageId}")
    public ResponseEntity<?> modifierMessage(
            @PathVariable Long messageId,
            @RequestParam Long utilisateurId,
            @Valid @RequestBody MessageUpdateDto dto
    ) {
        try {
            return ResponseEntity.ok(messageService.modifierMessage(messageId, utilisateurId, dto));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
    @DeleteMapping("/{messageId}")
    public ResponseEntity<?> supprimerMessage(
            @PathVariable Long messageId,
            @RequestParam Long utilisateurId
    ) {
        try {
            messageService.supprimerMessage(messageId, utilisateurId);
            return ResponseEntity.ok(Map.of("message", "Message supprimé avec succès."));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
    @GetMapping("/conversations/{userId}/recherche")
    public ResponseEntity<List<ConversationDto>> rechercherConversations(
            @PathVariable Long userId,
            @RequestParam(required = false) String motCle) {
        return ResponseEntity.ok(messageService.rechercherConversations(userId, motCle));
    }
}