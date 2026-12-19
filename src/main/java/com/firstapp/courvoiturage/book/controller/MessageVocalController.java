package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.DTO.MessageDto;
import com.firstapp.courvoiturage.book.DTO.MessageGroupeDto;
import com.firstapp.courvoiturage.book.service.MessageGroupeService;
import com.firstapp.courvoiturage.book.service.MessageService;
import com.firstapp.courvoiturage.book.service.UtilisateurCourantService;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
public class MessageVocalController {

    private final MessageService messageService;
    private final MessageGroupeService messageGroupeService;
    private final UtilisateurCourantService utilisateurCourant;

    /** 🔒 L'expéditeur doit être l'utilisateur connecté (JWT). */
    private void verifierQueCestMoi(Long id) {
        if (id == null || !id.equals(utilisateurCourant.get().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé.");
        }
    }

    // Message vocal privé (entre 2 utilisateurs)
    @PostMapping(value = "/vocal", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MessageDto> envoyerMessageVocal(
            @RequestParam Long expediteurId,
            @RequestParam Long destinataireId,
            @RequestParam(required = false) Integer duree,
            @RequestParam("audio") MultipartFile audio) {

        verifierQueCestMoi(expediteurId);
        MessageDto dto = messageService.envoyerMessageVocal(expediteurId, destinataireId, audio, duree);
        return ResponseEntity.ok(dto);
    }

    // Message vocal de groupe
    @PostMapping(value = "/groupe/vocal", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MessageGroupeDto> envoyerMessageVocalGroupe(
            @RequestParam Long groupeId,
            @RequestParam Long auteurId,
            @RequestParam(required = false) Integer duree,
            @RequestParam("audio") MultipartFile audio) {

        verifierQueCestMoi(auteurId);
        MessageGroupeDto dto = messageGroupeService.envoyerMessageVocal(groupeId, auteurId, audio, duree);
        return ResponseEntity.ok(dto);
    }
}