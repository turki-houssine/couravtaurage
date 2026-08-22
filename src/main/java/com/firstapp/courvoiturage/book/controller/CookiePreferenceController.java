package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.DTO.CookiePreferenceDto;
import com.firstapp.courvoiturage.book.service.CookiePreferenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cookies")
@RequiredArgsConstructor
public class CookiePreferenceController {

    private final CookiePreferenceService service;

    @GetMapping("/preferences")
    public ResponseEntity<CookiePreferenceDto> getPreferences(
            @RequestParam(required = false) String anonymousId) {
        CookiePreferenceDto dto = service.getPreferences(anonymousId);
        if (dto == null) {
            return ResponseEntity.noContent().build(); // front affiche la bannière si 204
        }
        return ResponseEntity.ok(dto);
    }

    @PostMapping("/preferences")
    public ResponseEntity<CookiePreferenceDto> savePreferences(@RequestBody CookiePreferenceDto dto) {
        return ResponseEntity.ok(service.savePreferences(dto));
    }
}