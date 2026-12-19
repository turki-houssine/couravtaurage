package com.firstapp.courvoiturage.book.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Temps réel par SSE (Server-Sent Events) : chaque navigateur connecté garde une connexion
 * ouverte, et le serveur lui envoie les nouveautés (messages, appels...) dès qu'elles arrivent.
 * Remplace le "polling" (questions toutes les 3 à 15 secondes).
 * Une seule instance sur Render → une simple Map en mémoire suffit.
 */
@Slf4j
@Service
public class TempsReelService {

    private static final long DUREE_CONNEXION_MS = 30 * 60 * 1000L; // le navigateur se reconnecte tout seul

    private final Map<Long, List<SseEmitter>> connexions = new ConcurrentHashMap<>();

    public SseEmitter abonner(Long utilisateurId) {
        SseEmitter emitter = new SseEmitter(DUREE_CONNEXION_MS);
        connexions.computeIfAbsent(utilisateurId, id -> new CopyOnWriteArrayList<>()).add(emitter);

        Runnable retirer = () -> retirer(utilisateurId, emitter);
        emitter.onCompletion(retirer);
        emitter.onTimeout(retirer);
        emitter.onError(e -> retirer.run());

        envoyerA(utilisateurId, emitter, "connecte", Map.of("ok", true));
        return emitter;
    }

    /** Envoie un événement à tous les onglets ouverts d'un utilisateur. */
    public void envoyer(Long utilisateurId, String evenement, Object donnees) {
        if (utilisateurId == null) return;
        List<SseEmitter> liste = connexions.get(utilisateurId);
        if (liste == null) return;
        for (SseEmitter emitter : liste) {
            envoyerA(utilisateurId, emitter, evenement, donnees);
        }
    }

    public void envoyerAPlusieurs(Collection<Long> utilisateurIds, String evenement, Object donnees) {
        utilisateurIds.stream().distinct().forEach(id -> envoyer(id, evenement, donnees));
    }

    public boolean estConnecte(Long utilisateurId) {
        List<SseEmitter> liste = connexions.get(utilisateurId);
        return liste != null && !liste.isEmpty();
    }

    // Un petit "ping" toutes les 25 s pour que Render ne coupe pas les connexions inactives
    @Scheduled(fixedRate = 25000)
    public void battement() {
        connexions.forEach((id, liste) -> {
            for (SseEmitter emitter : liste) {
                try {
                    emitter.send(SseEmitter.event().comment("ping"));
                } catch (Exception e) {
                    retirer(id, emitter);
                }
            }
        });
    }

    private void envoyerA(Long utilisateurId, SseEmitter emitter, String evenement, Object donnees) {
        try {
            emitter.send(SseEmitter.event().name(evenement).data(donnees, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            retirer(utilisateurId, emitter);
        }
    }

    private void retirer(Long utilisateurId, SseEmitter emitter) {
        List<SseEmitter> liste = connexions.get(utilisateurId);
        if (liste != null) {
            liste.remove(emitter);
            if (liste.isEmpty()) connexions.remove(utilisateurId, liste);
        }
    }
}
