package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.DTO.CookiePreferenceDto;
import com.firstapp.courvoiturage.book.entity.CookiePreference;
import com.firstapp.courvoiturage.book.repository.CookiePreferenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CookiePreferenceService {

    private final CookiePreferenceRepository repository;

    private String currentUserEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName(); // ton JwtFilter met l'email comme subject
        }
        return null;
    }

    public CookiePreferenceDto getPreferences(String anonymousId) {
        String email = currentUserEmail();
        Optional<CookiePreference> pref = Optional.empty();

        if (email != null) {
            pref = repository.findByUserEmail(email);
        }
        if (pref.isEmpty() && anonymousId != null) {
            pref = repository.findByAnonymousId(anonymousId);
        }

        return pref.map(this::toDto).orElse(null); // null => pas encore de choix
    }

    public CookiePreferenceDto savePreferences(CookiePreferenceDto dto) {
        String email = currentUserEmail();
        CookiePreference entity = null;

        if (email != null) {
            entity = repository.findByUserEmail(email).orElse(null);
        }
        if (entity == null && dto.getAnonymousId() != null) {
            entity = repository.findByAnonymousId(dto.getAnonymousId()).orElse(null);
        }
        if (entity == null) {
            entity = new CookiePreference();
            entity.setAnonymousId(dto.getAnonymousId());
        }

        // Dès que l'utilisateur est connecté, on lie l'enregistrement à son compte
        if (email != null) {
            entity.setUserEmail(email);
        }

        entity.setEssential(true);
        entity.setAnalytics(dto.isAnalytics());
        entity.setMarketing(dto.isMarketing());

        repository.save(entity);
        return toDto(entity);
    }

    private CookiePreferenceDto toDto(CookiePreference e) {
        CookiePreferenceDto dto = new CookiePreferenceDto();
        dto.setAnonymousId(e.getAnonymousId());
        dto.setEssential(true);
        dto.setAnalytics(e.isAnalytics());
        dto.setMarketing(e.isMarketing());
        return dto;
    }
}