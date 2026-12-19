package com.firstapp.courvoiturage.book.controller;
import lombok.extern.slf4j.Slf4j;
import com.firstapp.courvoiturage.book.DTO.Assistantchatrequestdto;
import com.firstapp.courvoiturage.book.DTO.Assistantchatresponsedto;
import com.firstapp.courvoiturage.book.DTO.AssistantConfirmRequestDto;
import com.firstapp.courvoiturage.book.DTO.AssistantConversationResumeDto;
import com.firstapp.courvoiturage.book.DTO.AssistantMessageDto;
import com.firstapp.courvoiturage.book.DTO.AssistantRenommerConversationRequest;
import com.firstapp.courvoiturage.book.service.AssistantService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
@Slf4j
@RestController
@RequestMapping("/api/assistant")
@RequiredArgsConstructor
public class AssistantController {

    private final AssistantService assistantService;

    @PostMapping("/chat")
    public ResponseEntity<Assistantchatresponsedto> chat(@RequestBody Assistantchatrequestdto request,
                                                         Authentication authentication) throws Exception {
        String email = authentication.getName(); // vient du JWT, pas du body
        Assistantchatresponsedto response = assistantService.chat(
                email,
                request.getConversationId(),
                request.getMessage()
        );
        return ResponseEntity.ok(response);
    }

    // Envoi d'un message vocal à l'assistant.
    // multipart/form-data avec un champ "audio" (fichier) et un paramètre
    // optionnel "conversationId" (peut être absent pour créer une nouvelle conversation).
    @PostMapping(value = "/chat-audio", consumes = "multipart/form-data")
    public ResponseEntity<Assistantchatresponsedto> chatAudio(
            @RequestParam("audio") MultipartFile audio,
            @RequestParam(value = "conversationId", required = false) Long conversationId,
            Authentication authentication) throws Exception {
        String email = authentication.getName();
        Assistantchatresponsedto response = assistantService.chatAvecAudio(
                email,
                conversationId,
                audio
        );
        return ResponseEntity.ok(response);
    }

    @PostMapping("/confirm")
    public ResponseEntity<Assistantchatresponsedto> confirm(@RequestBody AssistantConfirmRequestDto request,
                                                            Authentication authentication) throws Exception {
        String email = authentication.getName();
        Assistantchatresponsedto response = assistantService.confirmer(
                email,
                request.getConversationId(),
                request.getActionId(),
                request.isConfirmer()
        );
        return ResponseEntity.ok(response);
    }

    // Liste des conversations de l'utilisateur connecté, la plus récente en premier.
    @GetMapping("/conversations")
    public ResponseEntity<List<AssistantConversationResumeDto>> listerConversations(Authentication authentication) {
        String email = authentication.getName();
        List<AssistantConversationResumeDto> conversations = assistantService.listerConversations(email);
        return ResponseEntity.ok(conversations);
    }

    // Historique des messages d'une conversation précise.
    // La vérification de propriété est faite côté service.
    @GetMapping("/conversations/{conversationId}/messages")
    public ResponseEntity<List<AssistantMessageDto>> obtenirMessages(
            @PathVariable Long conversationId,
            Authentication authentication) {
        String email = authentication.getName();
        List<AssistantMessageDto> messages = assistantService.obtenirMessages(email, conversationId);
        return ResponseEntity.ok(messages);
    }

    // ── AJOUT : supprime une conversation (et tous ses messages) ──
    @DeleteMapping("/conversations/{conversationId}")
    public ResponseEntity<Void> supprimerConversation(
            @PathVariable Long conversationId,
            Authentication authentication) {
        String email = authentication.getName();
        assistantService.supprimerConversation(email, conversationId);
        return ResponseEntity.noContent().build();
    }

    // ── AJOUT : renomme une conversation. Body attendu : { "titre": "Nouveau titre" } ──
    @PutMapping("/conversations/{conversationId}/titre")
    public ResponseEntity<AssistantConversationResumeDto> renommerConversation(
            @PathVariable Long conversationId,
            @RequestBody AssistantRenommerConversationRequest request,
            Authentication authentication) {
        String email = authentication.getName();
        AssistantConversationResumeDto conversation =
                assistantService.renommerConversation(email, conversationId, request.getTitre());
        return ResponseEntity.ok(conversation);
    }

    @GetMapping("/quota")
    public ResponseEntity<Map<String, Object>> quota(Authentication authentication) {
        return ResponseEntity.ok(assistantService.obtenirQuota(authentication.getName()));
    }


    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, String>> handleRuntime(RuntimeException e) {
        log.warn("Erreur assistant : {}", e.getMessage());
        return ResponseEntity.badRequest()
                .body(Map.of("erreur", e.getMessage() != null ? e.getMessage() : "Erreur inconnue."));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleException(Exception e) {
        log.error("Erreur assistant", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("erreur", "Une erreur est survenue, réessaie dans un instant."));
    }
}