package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.service.TempsReelService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Flux temps réel (SSE). Le navigateur l'ouvre avec fetch + en-tête Authorization (JWT).
 *
 * ⚠️ Volontairement SANS JPA : avec "open-in-view", une requête JPA ici garderait une connexion
 * à la base ouverte pendant toute la durée du flux (jusqu'à 30 min), et le pool (5 connexions)
 * serait vite plein. JdbcTemplate rend la connexion tout de suite.
 */
@RestController
@RequiredArgsConstructor
public class TempsReelController {

    private final TempsReelService tempsReelService;
    private final JdbcTemplate jdbcTemplate;

    private final Map<String, Long> idsParEmail = new ConcurrentHashMap<>();

    @GetMapping(value = "/api/temps-reel", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter flux(HttpServletResponse response) {
        Long moi = utilisateurConnecte();
        // Pas de mise en mémoire tampon par les proxys (Render) : les événements partent tout de suite
        response.setHeader("Cache-Control", "no-cache");
        response.setHeader("X-Accel-Buffering", "no");
        return tempsReelService.abonner(moi);
    }

    private Long utilisateurConnecte() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null || "anonymousUser".equals(auth.getName())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Connexion requise.");
        }
        String email = auth.getName();
        Long enCache = idsParEmail.get(email);
        if (enCache != null) return enCache;

        List<Long> ids = jdbcTemplate.queryForList("SELECT id FROM utilisateur WHERE email = ?", Long.class, email);
        if (ids.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Utilisateur introuvable.");
        }
        idsParEmail.put(email, ids.get(0));
        return ids.get(0);
    }
}
