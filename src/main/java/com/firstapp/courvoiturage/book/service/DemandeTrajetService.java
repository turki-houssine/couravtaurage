package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.entity.*;
import com.firstapp.courvoiturage.book.repository.DemandeTrajetRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

/** 🙋 Demandes de trajet des passagers, proposées aux conducteurs. */
@Slf4j
@Service
@RequiredArgsConstructor
public class DemandeTrajetService {

    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");
    private static final int MAX_DEMANDES = 5;

    private final DemandeTrajetRepository demandeRepository;
    private final NotificationService notificationService;

    @Transactional
    public Map<String, Object> creer(Utilisateur moi, String depart, String arrivee, LocalDate date,
                                     String moment, Integer places, String message) {
        if (depart == null || depart.isBlank() || arrivee == null || arrivee.isBlank() || date == null) {
            throw new RuntimeException("Indiquez le départ, l'arrivée et la date.");
        }
        if (date.isBefore(LocalDate.now(TUNIS))) throw new RuntimeException("La date est déjà passée.");
        if (demandeRepository.countByPassagerIdAndDateGreaterThanEqual(moi.getId(), LocalDate.now(TUNIS)) >= MAX_DEMANDES) {
            throw new RuntimeException("Maximum " + MAX_DEMANDES + " demandes en cours.");
        }
        DemandeTrajet d = new DemandeTrajet();
        d.setPassager(moi);
        d.setVilleDepart(depart.trim());
        d.setVilleArrivee(arrivee.trim());
        d.setDate(date);
        d.setMoment(moment == null || moment.isBlank() ? null : moment.trim());
        d.setNombrePlaces(places == null || places < 1 ? 1 : Math.min(places, 8));
        d.setMessage(message == null || message.isBlank() ? null : message.trim().substring(0, Math.min(message.trim().length(), 300)));
        d.setDateCreation(LocalDateTime.now(TUNIS));
        return versMap(demandeRepository.save(d));
    }

    /** Demandes à venir (pour les conducteurs), avec filtre facultatif sur les villes. */
    public List<Map<String, Object>> ouvertes(Long moiId, String depart, String arrivee) {
        String dep = normaliser(depart), arr = normaliser(arrivee);
        return demandeRepository.findByDateGreaterThanEqualOrderByDateAsc(LocalDate.now(TUNIS)).stream()
                .filter(d -> !Boolean.TRUE.equals(d.getPourvue()))
                .filter(d -> moiId == null || !d.getPassager().getId().equals(moiId))
                .filter(d -> dep.isEmpty() || correspond(normaliser(d.getVilleDepart()), dep))
                .filter(d -> arr.isEmpty() || correspond(normaliser(d.getVilleArrivee()), arr))
                .limit(50)
                .map(this::versMap)
                .toList();
    }

    public List<Map<String, Object>> mesDemandes(Long moiId) {
        return demandeRepository.findByPassagerIdOrderByDateAsc(moiId).stream()
                .filter(d -> !d.getDate().isBefore(LocalDate.now(TUNIS)))
                .map(this::versMap).toList();
    }

    public void supprimer(Long moiId, Long id) {
        demandeRepository.findById(id)
                .filter(d -> d.getPassager().getId().equals(moiId))
                .ifPresent(demandeRepository::delete);
    }

    /** Appelé quand un trajet est publié : les passagers qui le cherchaient sont prévenus. */
    @Transactional
    public void notifierCorrespondances(Trajet trajet) {
        try {
            if (trajet.getDateDepart() == null) return;
            String dep = normaliser(trajet.getVilleDepart()), arr = normaliser(trajet.getVilleArrivee());
            Long conducteurId = trajet.getConducteur() != null ? trajet.getConducteur().getId() : null;
            for (DemandeTrajet d : demandeRepository.findByDate(trajet.getDateDepart().toLocalDate())) {
                if (Boolean.TRUE.equals(d.getPourvue())) continue;
                if (d.getPassager().getId().equals(conducteurId)) continue;
                if (!correspond(dep, normaliser(d.getVilleDepart())) || !correspond(arr, normaliser(d.getVilleArrivee()))) continue;
                d.setPourvue(true);
                demandeRepository.save(d);
                notificationService.creerNotification(d.getPassager(), trajet, TypeNotification.ALERTE_TRAJET,
                        "🙋 Bonne nouvelle ! Un conducteur propose " + trajet.getVilleDepart() + " → " + trajet.getVilleArrivee()
                                + " à " + trajet.getDateDepart().toLocalTime().toString().substring(0, 5)
                                + ", comme vous le cherchiez. Réservez vite !");
            }
        } catch (Exception e) {
            log.warn("Demandes de trajet non notifiées : {}", e.getMessage());
        }
    }

    private static boolean correspond(String a, String b) {
        return !a.isEmpty() && !b.isEmpty() && (a.contains(b) || b.contains(a));
    }

    private static String normaliser(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim();
    }

    private Map<String, Object> versMap(DemandeTrajet d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("villeDepart", d.getVilleDepart());
        m.put("villeArrivee", d.getVilleArrivee());
        m.put("date", d.getDate().toString());
        m.put("moment", d.getMoment());
        m.put("nombrePlaces", d.getNombrePlaces());
        m.put("message", d.getMessage());
        m.put("pourvue", Boolean.TRUE.equals(d.getPourvue()));
        m.put("passagerId", d.getPassager().getId());
        m.put("passagerPrenom", d.getPassager().getPrenom());
        m.put("passagerPhotoUrl", d.getPassager().getPhotoUrl());
        return m;
    }
}
