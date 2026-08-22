package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.DTO.MessageGroupeCreateDto;
import com.firstapp.courvoiturage.book.service.MessageGroupeService;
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

    @PostMapping
    public ResponseEntity<?> envoyerMessage(@Valid @RequestBody MessageGroupeCreateDto dto) {
        try {
            return ResponseEntity.ok(messageGroupeService.envoyerMessage(dto));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/groupe/{groupeId}")
    public ResponseEntity<?> getMessagesDuGroupe(@PathVariable Long groupeId) {
        try {
            return ResponseEntity.ok(messageGroupeService.getMessagesDuGroupe(groupeId));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
}