package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.entity.*;
import com.firstapp.courvoiturage.book.repository.SignalementRepository;
import com.firstapp.courvoiturage.book.repository.TrajetRepository;
import com.firstapp.courvoiturage.book.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SignalementService {

    private final SignalementRepository signalementRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final TrajetRepository trajetRepository;
    private final NotificationService notificationService;

    @Transactional
    public void signaler(Utilisateur auteur, Long utilisateurId, Long trajetId, String motif, String details) {
        if (utilisateurId == null && trajetId == null) {
            throw new RuntimeException("Indiquez la personne ou le trajet à signaler.");
        }
        Signalement.Motif m;
        try {
            m = Signalement.Motif.valueOf(motif);
        } catch (Exception e) {
            throw new RuntimeException("Motif inconnu.");
        }
        Utilisateur signale = utilisateurId == null ? null : utilisateurRepository.findById(utilisateurId)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));
        Trajet trajet = trajetId == null ? null : trajetRepository.findById(trajetId)
                .orElseThrow(() -> new RuntimeException("Trajet introuvable."));
        if (signale != null && signale.getId().equals(auteur.getId())) {
            throw new RuntimeException("Vous ne pouvez pas vous signaler vous-même.");
        }

        // Un seul signalement par personne/trajet et par 24 h, pour éviter les abus
        LocalDateTime hier = LocalDateTime.now().minusDays(1);
        boolean doublon = signale != null
                ? signalementRepository.existsByAuteurIdAndUtilisateurSignaleIdAndDateCreationAfter(auteur.getId(), signale.getId(), hier)
                : signalementRepository.existsByAuteurIdAndTrajetIdAndDateCreationAfter(auteur.getId(), trajet.getId(), hier);
        if (doublon) throw new RuntimeException("Vous avez déjà fait ce signalement. Il est en cours d'examen.");

        Signalement s = new Signalement();
        s.setAuteur(auteur);
        s.setUtilisateurSignale(signale);
        s.setTrajet(trajet);
        s.setMotif(m);
        s.setDetails(details == null ? null : details.trim().substring(0, Math.min(details.trim().length(), 1000)));
        s.setDateCreation(LocalDateTime.now());
        signalementRepository.save(s);

        // Les administrateurs sont prévenus
        String cible = signale != null ? signale.getPrenom() + " " + signale.getNom()
                : "le trajet " + trajet.getVilleDepart() + " → " + trajet.getVilleArrivee();
        for (Utilisateur admin : utilisateurRepository.findAll()) {
            if (admin.getRole() == Role.ADMIN || admin.getRole() == Role.SUPER_ADMIN) {
                notificationService.creerNotification(admin, trajet, TypeNotification.SIGNALEMENT,
                        "🚩 Nouveau signalement (" + libelle(m) + ") concernant " + cible + ".");
            }
        }
    }

    public List<Map<String, Object>> tous() {
        return signalementRepository.findAllByOrderByDateCreationDesc().stream().map(this::versMap).toList();
    }

    @Transactional
    public Map<String, Object> traiter(Long id, String statut, String noteAdmin) {
        Signalement s = signalementRepository.findById(id).orElseThrow(() -> new RuntimeException("Signalement introuvable."));
        s.setStatut(Signalement.Statut.valueOf(statut));
        s.setNoteAdmin(noteAdmin);
        s.setDateTraitement(LocalDateTime.now());
        return versMap(signalementRepository.save(s));
    }

    public long enAttente() {
        return signalementRepository.countByStatut(Signalement.Statut.EN_ATTENTE);
    }

    private static String libelle(Signalement.Motif m) {
        return switch (m) {
            case COMPORTEMENT -> "comportement";
            case ARNAQUE -> "arnaque";
            case ABSENT -> "absent au rendez-vous";
            case CONDUITE_DANGEREUSE -> "conduite dangereuse";
            case CONTENU_INAPPROPRIE -> "contenu inapproprié";
            case AUTRE -> "autre";
        };
    }

    private Map<String, Object> versMap(Signalement s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("motif", s.getMotif().name());
        m.put("motifLibelle", libelle(s.getMotif()));
        m.put("details", s.getDetails());
        m.put("statut", s.getStatut().name());
        m.put("noteAdmin", s.getNoteAdmin());
        m.put("dateCreation", s.getDateCreation());
        m.put("auteurId", s.getAuteur().getId());
        m.put("auteurNom", s.getAuteur().getPrenom() + " " + s.getAuteur().getNom());
        if (s.getUtilisateurSignale() != null) {
            m.put("utilisateurSignaleId", s.getUtilisateurSignale().getId());
            m.put("utilisateurSignaleNom", s.getUtilisateurSignale().getPrenom() + " " + s.getUtilisateurSignale().getNom());
            m.put("utilisateurSignaleEmail", s.getUtilisateurSignale().getEmail());
        }
        if (s.getTrajet() != null) {
            m.put("trajetId", s.getTrajet().getId());
            m.put("trajetLibelle", s.getTrajet().getVilleDepart() + " → " + s.getTrajet().getVilleArrivee());
        }
        return m;
    }
}
