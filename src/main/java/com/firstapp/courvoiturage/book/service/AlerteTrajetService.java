package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.entity.AlerteTrajet;
import com.firstapp.courvoiturage.book.entity.Trajet;
import com.firstapp.courvoiturage.book.entity.TypeNotification;
import com.firstapp.courvoiturage.book.entity.Utilisateur;
import com.firstapp.courvoiturage.book.repository.AlerteTrajetRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Alertes de trajet : on prévient l'utilisateur dès qu'un trajet correspondant est publié. */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlerteTrajetService {

    private static final int MAX_ALERTES = 10;
    private static final DateTimeFormatter FORMAT_DATE =
            DateTimeFormatter.ofPattern("EEEE d MMMM 'à' HH'h'mm", Locale.FRENCH);

    private final AlerteTrajetRepository alerteRepository;
    private final NotificationService notificationService;

    public List<Map<String, Object>> mesAlertes(Long utilisateurId) {
        return alerteRepository.findByUtilisateurIdOrderByDateCreationDesc(utilisateurId).stream()
                .map(this::versMap)
                .toList();
    }

    public Map<String, Object> creer(Utilisateur moi, String villeDepart, String villeArrivee, LocalDate date) {
        if (villeDepart == null || villeDepart.isBlank() || villeArrivee == null || villeArrivee.isBlank()) {
            throw new RuntimeException("Indiquez la ville de départ et la ville d'arrivée.");
        }
        if (date != null && date.isBefore(LocalDate.now())) {
            throw new RuntimeException("La date est déjà passée.");
        }
        if (alerteRepository.countByUtilisateurId(moi.getId()) >= MAX_ALERTES) {
            throw new RuntimeException("Maximum " + MAX_ALERTES + " alertes. Supprimez-en une d'abord.");
        }
        AlerteTrajet a = new AlerteTrajet();
        a.setUtilisateur(moi);
        a.setVilleDepart(villeDepart.trim());
        a.setVilleArrivee(villeArrivee.trim());
        a.setDate(date);
        a.setDateCreation(LocalDateTime.now());
        return versMap(alerteRepository.save(a));
    }

    public void supprimer(Long utilisateurId, Long alerteId) {
        alerteRepository.findById(alerteId)
                .filter(a -> a.getUtilisateur().getId().equals(utilisateurId))
                .ifPresent(alerteRepository::delete);
    }

    /** Appelé quand un trajet vient d'être publié. */
    public void notifierCorrespondances(Trajet trajet) {
        try {
            String depart = normaliser(trajet.getVilleDepart());
            String arrivee = normaliser(trajet.getVilleArrivee());
            LocalDate jour = trajet.getDateDepart() != null ? trajet.getDateDepart().toLocalDate() : null;
            Long conducteurId = trajet.getConducteur() != null ? trajet.getConducteur().getId() : null;

            for (AlerteTrajet a : alerteRepository.findActives(LocalDate.now())) {
                if (a.getUtilisateur().getId().equals(conducteurId)) continue;
                if (a.getDate() != null && !a.getDate().equals(jour)) continue;
                if (!correspond(depart, normaliser(a.getVilleDepart()))) continue;
                if (!correspond(arrivee, normaliser(a.getVilleArrivee()))) continue;

                String quand = trajet.getDateDepart() != null ? " le " + trajet.getDateDepart().format(FORMAT_DATE) : "";
                notificationService.creerNotification(a.getUtilisateur(), trajet, TypeNotification.ALERTE_TRAJET,
                        "🔔 Nouveau trajet " + trajet.getVilleDepart() + " → " + trajet.getVilleArrivee() + quand
                                + (trajet.getPrixParPlace() != null ? " (" + trajet.getPrixParPlace() + " DT)" : "") + ".");
            }
        } catch (Exception e) {
            // Une alerte ne doit jamais empêcher la publication du trajet
            log.warn("Alertes de trajet non envoyées : {}", e.getMessage());
        }
    }

    @Scheduled(cron = "0 15 3 * * *") // chaque nuit : on retire les alertes dont la date est passée
    public void nettoyer() {
        alerteRepository.supprimerPerimees(LocalDate.now());
    }

    /** « Kélibia, Nabeul, Tunisie » correspond à l'alerte « kelibia » (accents et majuscules ignorés). */
    private boolean correspond(String villeTrajet, String villeAlerte) {
        if (villeTrajet.isEmpty() || villeAlerte.isEmpty()) return false;
        return villeTrajet.contains(villeAlerte) || villeAlerte.contains(villeTrajet);
    }

    private static String normaliser(String s) {
        if (s == null) return "";
        String sansAccents = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sansAccents.toLowerCase(Locale.ROOT).trim();
    }

    private Map<String, Object> versMap(AlerteTrajet a) {
        return Map.of(
                "id", a.getId(),
                "villeDepart", a.getVilleDepart(),
                "villeArrivee", a.getVilleArrivee(),
                "date", a.getDate() == null ? "" : a.getDate().toString());
    }
}
