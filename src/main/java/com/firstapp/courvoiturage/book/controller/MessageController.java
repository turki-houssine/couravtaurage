package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.DTO.ConversationDto;
import com.firstapp.courvoiturage.book.DTO.MessageCreateDto;
import com.firstapp.courvoiturage.book.DTO.MessageDto;
import com.firstapp.courvoiturage.book.DTO.MessageUpdateDto;
import com.firstapp.courvoiturage.book.service.MessageService;
import com.firstapp.courvoiturage.book.service.UtilisateurCourantService;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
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
    private final UtilisateurCourantService utilisateurCourant;

    /** 🔒 Refuse si l'id envoyé par le navigateur n'est pas celui de l'utilisateur connecté (JWT). */
    private void verifierQueCestMoi(Long id) {
        if (id == null || !id.equals(utilisateurCourant.get().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé.");
        }
    }

    // Envoyer un nouveau message
    @PostMapping
    public ResponseEntity<?> envoyerMessage(@Valid @RequestBody MessageCreateDto dto) {
        verifierQueCestMoi(dto.getExpediteurId());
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
        verifierQueCestMoi(userId1);
        if (taille == null) {
            return messageService.getConversation(userId1, userId2);
        }
        return messageService.getConversationPage(userId1, userId2, taille, avantId);
    }

    // Réagir à un message (même emoji une 2e fois = retirer la réaction)
    @PostMapping("/{messageId}/reaction")
    public ResponseEntity<?> reagir(@PathVariable Long messageId, @RequestParam String emoji) {
        Long moi = utilisateurCourant.get().getId();
        try {
            return ResponseEntity.ok(messageService.reagir(moi, messageId, emoji));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    // « En train d'écrire… » (envoyé par le navigateur toutes les ~3 s pendant la saisie)
    @PostMapping("/ecriture")
    public ResponseEntity<?> ecriture(@RequestParam Long destinataireId) {
        messageService.signalerEcriture(utilisateurCourant.get().getId(), destinataireId);
        return ResponseEntity.noContent().build();
    }

    // Marque comme lus les messages reçus de "autreId" (quand un message arrive en temps réel)
    @PostMapping("/lus")
    public ResponseEntity<?> marquerLus(@RequestParam Long lecteurId, @RequestParam Long autreId) {
        verifierQueCestMoi(lecteurId);
        messageService.marquerCommeLus(lecteurId, autreId);
        return ResponseEntity.ok(Map.of("ok", true));
    }

    // Liste des conversations d'un utilisateur (inbox, comme Messenger)
    @GetMapping("/conversations/{userId}")
    public List<ConversationDto> getConversations(@PathVariable Long userId) {
        verifierQueCestMoi(userId);
        return messageService.getConversations(userId);
    }

    // Compteur total de messages non lus (pour badge dans navbar par ex.)
    @GetMapping("/non-lus/{userId}")
    public Map<String, Long> getTotalNonLus(@PathVariable Long userId) {
        verifierQueCestMoi(userId);
        return Map.of("total", messageService.getTotalNonLus(userId));
    }
    // Modifier un message existant
    @PutMapping("/{messageId}")
    public ResponseEntity<?> modifierMessage(
            @PathVariable Long messageId,
            @RequestParam Long utilisateurId,
            @Valid @RequestBody MessageUpdateDto dto
    ) {
        verifierQueCestMoi(utilisateurId);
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
        verifierQueCestMoi(utilisateurId);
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
        verifierQueCestMoi(userId);
        return ResponseEntity.ok(messageService.rechercherConversations(userId, motCle));
    }
}