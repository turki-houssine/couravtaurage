package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.DTO.BlacklistDto;
import com.firstapp.courvoiturage.book.entity.Blacklist;
import com.firstapp.courvoiturage.book.service.BlacklistService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/blacklist")
@CrossOrigin(origins = "http://localhost:4200")
@RequiredArgsConstructor
public class BlacklistController {

    private final BlacklistService blacklistService;

    @PostMapping("/{utilisateurId}/bloquer/{utilisateurBloqueId}")
    public ResponseEntity<?> bloquer(@PathVariable Long utilisateurId, @PathVariable Long utilisateurBloqueId) {
        try {
            Blacklist blacklist = blacklistService.bloquerUtilisateur(utilisateurId, utilisateurBloqueId);
            return ResponseEntity.ok(BlacklistDto.from(blacklist));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @DeleteMapping("/{utilisateurId}/debloquer/{utilisateurBloqueId}")
    public ResponseEntity<?> debloquer(@PathVariable Long utilisateurId, @PathVariable Long utilisateurBloqueId) {
        try {
            blacklistService.debloquerUtilisateur(utilisateurId, utilisateurBloqueId);
            return ResponseEntity.ok().build();
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @GetMapping("/{utilisateurId}")
    public List<BlacklistDto> getBlacklist(@PathVariable Long utilisateurId) {
        return blacklistService.getBlacklist(utilisateurId)
                .stream().map(BlacklistDto::from).toList();
    }

    @GetMapping("/{utilisateurId}/est-bloque/{utilisateurBloqueId}")
    public ResponseEntity<Boolean> estBloque(@PathVariable Long utilisateurId, @PathVariable Long utilisateurBloqueId) {
        return ResponseEntity.ok(blacklistService.estBloque(utilisateurId, utilisateurBloqueId));
    }
}