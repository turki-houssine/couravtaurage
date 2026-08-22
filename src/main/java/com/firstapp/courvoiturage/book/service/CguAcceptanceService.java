package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.DTO.CguAcceptanceDto;
import com.firstapp.courvoiturage.book.entity.CguAcceptance;
import com.firstapp.courvoiturage.book.repository.CguAcceptanceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CguAcceptanceService {

    public static final String VERSION_ACTUELLE = "2.1";

    private final CguAcceptanceRepository repository;

    private String currentUserEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        return null;
    }

    public CguAcceptanceDto getStatut(String anonymousId) {
        String email = currentUserEmail();
        Optional<CguAcceptance> record = Optional.empty();

        if (email != null) {
            record = repository.findTopByUserEmailOrderByDateAcceptationDesc(email);
        }
        if (record.isEmpty() && anonymousId != null) {
            record = repository.findTopByAnonymousIdOrderByDateAcceptationDesc(anonymousId);
        }

        CguAcceptanceDto dto = new CguAcceptanceDto();
        dto.setVersion(VERSION_ACTUELLE);

        if (record.isPresent() && VERSION_ACTUELLE.equals(record.get().getVersion())) {
            dto.setAccepte(true);
            dto.setDateAcceptation(record.get().getDateAcceptation());
        } else {
            dto.setAccepte(false); // version pas encore acceptée (nouvelle version ou jamais accepté)
        }

        return dto;
    }

    public CguAcceptanceDto accepter(String anonymousId, String ipAdresse) {
        String email = currentUserEmail();

        CguAcceptance entity = CguAcceptance.builder()
                .anonymousId(anonymousId)
                .userEmail(email)
                .version(VERSION_ACTUELLE)
                .dateAcceptation(LocalDateTime.now())
                .ipAdresse(ipAdresse)
                .build();

        repository.save(entity);

        CguAcceptanceDto dto = new CguAcceptanceDto();
        dto.setVersion(VERSION_ACTUELLE);
        dto.setAccepte(true);
        dto.setDateAcceptation(entity.getDateAcceptation());
        return dto;
    }
}