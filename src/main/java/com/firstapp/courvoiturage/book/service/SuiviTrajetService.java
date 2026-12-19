package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.DTO.PositionDto;
import com.firstapp.courvoiturage.book.DTO.SuiviTrajetDto;
import com.firstapp.courvoiturage.book.entity.*;
import com.firstapp.courvoiturage.book.repository.ReservationRepository;
import com.firstapp.courvoiturage.book.repository.TrajetRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Suivi du conducteur en direct le jour du trajet.
 *  - Le téléphone du conducteur envoie sa position toutes les ~3 s.
 *  - La position est gardée EN MÉMOIRE (rien n'est écrit dans Supabase à chaque fois).
 *  - Elle est envoyée tout de suite par SSE aux passagers dont la réservation est confirmée.
 *  - Un lien temporaire permet à un proche de suivre le trajet sans compte.
 */
@Service
@RequiredArgsConstructor
public class SuiviTrajetService {

    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");
    private static final long INTERVALLE_MIN_MS = 1500;        // anti-abus : 1 position max toutes les 1,5 s
    private static final long RAFRAICHIR_PASSAGERS_MS = 60_000; // liste des passagers relue chaque minute
    private static final double DISTANCE_PROCHE_KM = 1.0;

    private final TrajetRepository trajetRepository;
    private final ReservationRepository reservationRepository;
    private final NotificationService notificationService;
    private final TempsReelService tempsReel;

    @Value("${app.frontend.url:http://localhost:4200}")
    private String frontendUrl;

    private static class Suivi {
        Long conducteurId;
        LocalDateTime demarreA;
        boolean arrive;
        boolean procheNotifie;
        PositionDto position;
        long dernierePositionMs;
        List<Long> passagers = List.of();
        long passagersLusMs;
    }

    private record Partage(Long trajetId, LocalDateTime expireA) {}

    private final Map<Long, Suivi> suivis = new ConcurrentHashMap<>();
    private final Map<String, Partage> partages = new ConcurrentHashMap<>();

    // ───────────── Conducteur ─────────────

    @Transactional
    public SuiviTrajetDto demarrer(Utilisateur moi, Long trajetId) {
        Trajet trajet = chargerTrajet(trajetId);
        verifierConducteur(trajet, moi);
        if (trajet.getStatut() == StatutTrajet.ANNULE || trajet.getStatut() == StatutTrajet.TERMINE) {
            throw new RuntimeException("Ce trajet est terminé ou annulé.");
        }
        if (!estLeJourDuTrajet(trajet)) {
            throw new RuntimeException("Le suivi en direct n'est possible que le jour du trajet.");
        }

        Suivi suivi = suivis.computeIfAbsent(trajetId, id -> new Suivi());
        boolean dejaDemarre = suivi.demarreA != null;
        suivi.conducteurId = moi.getId();
        if (!dejaDemarre) suivi.demarreA = LocalDateTime.now(TUNIS);
        suivi.passagers = passagersConfirmes(trajet);
        suivi.passagersLusMs = System.currentTimeMillis();

        if (!dejaDemarre) {
            String nomTrajet = trajet.getVilleDepart() + " → " + trajet.getVilleArrivee();
            notifierPassagers(trajet, "🚗 " + moi.getPrenom() + " a démarré le trajet " + nomTrajet
                    + ". Suivez sa position en direct depuis « Mes réservations ».");
            envoyerEtat(trajetId, suivi.passagers, "DEMARRE");
        }
        return versDto(trajet, suivi, true);
    }

    public void recevoirPosition(Utilisateur moi, Long trajetId, PositionDto dto) {
        Suivi suivi = suivis.get(trajetId);
        if (suivi == null || !Objects.equals(suivi.conducteurId, moi.getId())) {
            throw new RuntimeException("Le suivi de ce trajet n'est pas démarré.");
        }
        if (Math.abs(dto.getLat()) > 90 || Math.abs(dto.getLng()) > 180) {
            throw new RuntimeException("Position invalide.");
        }
        long maintenant = System.currentTimeMillis();
        if (maintenant - suivi.dernierePositionMs < INTERVALLE_MIN_MS) {
            return; // trop rapproché : ignoré sans erreur
        }
        suivi.dernierePositionMs = maintenant;

        dto.setTrajetId(trajetId);
        dto.setDate(LocalDateTime.now(TUNIS));
        suivi.position = dto;

        // La liste des passagers est relue au plus une fois par minute (pas de requête à chaque position)
        if (maintenant - suivi.passagersLusMs > RAFRAICHIR_PASSAGERS_MS) {
            rafraichirPassagers(trajetId, suivi);
        }
        tempsReel.envoyerAPlusieurs(suivi.passagers, "position", dto);

        // « Le conducteur est à moins de 1 km » (une seule fois, avant d'être arrivé au rendez-vous)
        if (!suivi.procheNotifie && !suivi.arrive) {
            verifierProximite(trajetId, suivi, dto);
        }
    }

    @Transactional
    public SuiviTrajetDto arriveAuRendezVous(Utilisateur moi, Long trajetId) {
        Trajet trajet = chargerTrajet(trajetId);
        verifierConducteur(trajet, moi);
        Suivi suivi = suivis.get(trajetId);
        if (suivi == null) throw new RuntimeException("Démarrez d'abord le trajet.");

        if (!suivi.arrive) {
            suivi.arrive = true;
            notifierPassagers(trajet, "📍 " + moi.getPrenom() + " est arrivé au point de rendez-vous ("
                    + trajet.getVilleDepart() + ").");
            envoyerEtat(trajetId, suivi.passagers, "ARRIVE");
        }
        return versDto(trajet, suivi, true);
    }

    @Transactional(readOnly = true)
    public void terminer(Utilisateur moi, Long trajetId) {
        Trajet trajet = chargerTrajet(trajetId);
        verifierConducteur(trajet, moi);
        Suivi suivi = suivis.remove(trajetId);
        partages.values().removeIf(p -> p.trajetId().equals(trajetId));
        if (suivi != null) envoyerEtat(trajetId, suivi.passagers, "TERMINE");
    }

    // ───────────── Passagers / partage ─────────────

    @Transactional(readOnly = true)
    public SuiviTrajetDto etat(Utilisateur moi, Long trajetId) {
        Trajet trajet = chargerTrajet(trajetId);
        verifierParticipant(trajet, moi);
        return versDto(trajet, suivis.get(trajetId), true);
    }

    @Transactional(readOnly = true)
    public Map<String, String> creerLienPartage(Utilisateur moi, Long trajetId) {
        Trajet trajet = chargerTrajet(trajetId);
        verifierParticipant(trajet, moi);
        if (!estLeJourDuTrajet(trajet)) {
            throw new RuntimeException("Le lien de suivi n'est disponible que le jour du trajet.");
        }
        String jeton = UUID.randomUUID().toString().replace("-", "");
        // Valable jusqu'à 12 h, et jamais plus que 8 h après l'heure de départ prévue
        LocalDateTime expire = LocalDateTime.now(TUNIS).plusHours(12);
        if (trajet.getDateDepart() != null && trajet.getDateDepart().plusHours(8).isBefore(expire)) {
            expire = trajet.getDateDepart().plusHours(8);
        }
        partages.put(jeton, new Partage(trajetId, expire));

        String base = frontendUrl.endsWith("/") ? frontendUrl.substring(0, frontendUrl.length() - 1) : frontendUrl;
        return Map.of("jeton", jeton, "url", base + "/suivi/" + jeton);
    }

    /** Lien public (sans compte) : seulement ce qu'il faut pour suivre la voiture. */
    @Transactional(readOnly = true)
    public SuiviTrajetDto etatPublic(String jeton) {
        Partage partage = partages.get(jeton);
        if (partage == null || partage.expireA().isBefore(LocalDateTime.now(TUNIS))) {
            if (partage != null) partages.remove(jeton);
            throw new RuntimeException("Ce lien de suivi a expiré.");
        }
        Trajet trajet = chargerTrajet(partage.trajetId());
        SuiviTrajetDto dto = versDto(trajet, suivis.get(partage.trajetId()), false);
        return dto;
    }

    // Nettoyage : suivis oubliés (plus de position depuis 3 h) et liens expirés
    @Scheduled(fixedDelay = 600_000)
    public void nettoyer() {
        long limite = System.currentTimeMillis() - Duration.ofHours(3).toMillis();
        suivis.entrySet().removeIf(e -> {
            Suivi s = e.getValue();
            long derniere = s.dernierePositionMs > 0 ? s.dernierePositionMs
                    : s.demarreA.atZone(TUNIS).toInstant().toEpochMilli();
            return derniere < limite;
        });
        LocalDateTime maintenant = LocalDateTime.now(TUNIS);
        partages.values().removeIf(p -> p.expireA().isBefore(maintenant));
    }

    // ───────────── Outils ─────────────

    private Trajet chargerTrajet(Long trajetId) {
        return trajetRepository.findById(trajetId)
                .orElseThrow(() -> new RuntimeException("Trajet introuvable."));
    }

    private void verifierConducteur(Trajet trajet, Utilisateur moi) {
        if (trajet.getConducteur() == null || !trajet.getConducteur().getId().equals(moi.getId())) {
            throw new RuntimeException("Seul le conducteur de ce trajet peut faire cela.");
        }
    }

    private void verifierParticipant(Trajet trajet, Utilisateur moi) {
        boolean conducteur = trajet.getConducteur() != null && trajet.getConducteur().getId().equals(moi.getId());
        if (!conducteur && !passagersConfirmes(trajet).contains(moi.getId())) {
            throw new RuntimeException("Vous ne participez pas à ce trajet.");
        }
    }

    private List<Long> passagersConfirmes(Trajet trajet) {
        return reservationRepository.findByTrajetId(trajet.getId()).stream()
                .filter(r -> r.getStatut() == StatutReservation.CONFIRME && r.getPassager() != null)
                .map(r -> r.getPassager().getId())
                .distinct()
                .toList();
    }

    private void rafraichirPassagers(Long trajetId, Suivi suivi) {
        trajetRepository.findById(trajetId).ifPresent(t -> suivi.passagers = passagersConfirmes(t));
        suivi.passagersLusMs = System.currentTimeMillis();
    }

    private boolean estLeJourDuTrajet(Trajet trajet) {
        if (trajet.getDateDepart() == null) return false;
        long heures = Math.abs(Duration.between(LocalDateTime.now(TUNIS), trajet.getDateDepart()).toHours());
        return heures <= 12;
    }

    private void notifierPassagers(Trajet trajet, String message) {
        reservationRepository.findByTrajetId(trajet.getId()).stream()
                .filter(r -> r.getStatut() == StatutReservation.CONFIRME && r.getPassager() != null)
                .forEach(r -> notificationService.creerNotification(
                        r.getPassager(), trajet, TypeNotification.TRAJET_AUJOURD_HUI, message));
    }

    private void envoyerEtat(Long trajetId, List<Long> passagers, String statut) {
        tempsReel.envoyerAPlusieurs(passagers, "suivi", Map.of("trajetId", trajetId, "statut", statut));
    }

    private void verifierProximite(Long trajetId, Suivi suivi, PositionDto pos) {
        trajetRepository.findById(trajetId).ifPresent(trajet -> {
            if (trajet.getLatDepart() == null || trajet.getLngDepart() == null) return;
            double km = distanceKm(pos.getLat(), pos.getLng(), trajet.getLatDepart(), trajet.getLngDepart());
            if (km <= DISTANCE_PROCHE_KM) {
                suivi.procheNotifie = true;
                notifierPassagers(trajet, "🚗 Le conducteur est à moins de 1 km du point de départ ("
                        + trajet.getVilleDepart() + ").");
                envoyerEtat(trajetId, suivi.passagers, "PROCHE");
            }
        });
    }

    static double distanceKm(double lat1, double lng1, double lat2, double lng2) {
        double r = 6371;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * r * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private SuiviTrajetDto versDto(Trajet t, Suivi suivi, boolean complet) {
        SuiviTrajetDto dto = new SuiviTrajetDto();
        dto.setTrajetId(t.getId());
        dto.setActif(suivi != null);
        if (suivi != null) {
            dto.setArriveAuRdv(suivi.arrive);
            dto.setDemarreA(suivi.demarreA);
            dto.setPosition(suivi.position);
        }
        dto.setVilleDepart(t.getVilleDepart());
        dto.setLatDepart(t.getLatDepart());
        dto.setLngDepart(t.getLngDepart());
        dto.setVilleArrivee(t.getVilleArrivee());
        dto.setLatArrivee(t.getLatArrivee());
        dto.setLngArrivee(t.getLngArrivee());
        dto.setDateDepart(t.getDateDepart());

        Utilisateur c = t.getConducteur();
        if (c != null) {
            dto.setConducteurPrenom(c.getPrenom());
            // Lien public : seulement l'initiale du nom
            dto.setConducteurNom(complet ? c.getNom()
                    : (c.getNom() != null && !c.getNom().isEmpty() ? c.getNom().charAt(0) + "." : ""));
            if (complet) {
                dto.setConducteurId(c.getId());
                dto.setConducteurPhotoUrl(c.getPhotoUrl());
            }
        }
        Vehicule v = t.getVehicule();
        if (v != null) {
            StringBuilder sb = new StringBuilder();
            if (v.getMarque() != null) sb.append(v.getMarque()).append(' ');
            if (v.getModele() != null) sb.append(v.getModele());
            if (v.getCouleur() != null && !v.getCouleur().isBlank()) sb.append(" · ").append(v.getCouleur());
            dto.setVehicule(sb.toString().trim());
            dto.setImmatriculation(v.getImmatriculation());
        }
        return dto;
    }
}
