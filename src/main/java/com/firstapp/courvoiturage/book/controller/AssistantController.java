package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.DTO.Assistantchatrequestdto;
import com.firstapp.courvoiturage.book.DTO.Assistantchatresponsedto;
import com.firstapp.courvoiturage.book.DTO.AssistantConfirmRequestDto;
import com.firstapp.courvoiturage.book.DTO.AssistantConversationResumeDto;
import com.firstapp.courvoiturage.book.DTO.AssistantMessageDto;
import com.firstapp.courvoiturage.book.service.AssistantService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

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

    // Nouvel endpoint : envoi d'un message vocal à l'assistant.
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

    // ── AJOUT : liste des conversations de l'utilisateur connecté, la plus
    // récente en premier. Permet au frontend de recharger la dernière
    // conversation après fermeture/réouverture du composant. ──
    @GetMapping("/conversations")
    public ResponseEntity<List<AssistantConversationResumeDto>> listerConversations(Authentication authentication) {
        String email = authentication.getName();
        List<AssistantConversationResumeDto> conversations = assistantService.listerConversations(email);
        return ResponseEntity.ok(conversations);
    }

    // ── AJOUT : historique des messages d'une conversation précise.
    // La vérification que la conversation appartient bien à l'utilisateur
    // connecté est faite côté service (jamais faire confiance à l'ID seul). ──
    @GetMapping("/conversations/{conversationId}/messages")
    public ResponseEntity<List<AssistantMessageDto>> obtenirMessages(
            @PathVariable Long conversationId,
            Authentication authentication) {
        String email = authentication.getName();
        List<AssistantMessageDto> messages = assistantService.obtenirMessages(email, conversationId);
        return ResponseEntity.ok(messages);
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, String>> handleRuntime(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("erreur", ex.getMessage() != null ? ex.getMessage() : "Erreur inconnue."));
    }
}