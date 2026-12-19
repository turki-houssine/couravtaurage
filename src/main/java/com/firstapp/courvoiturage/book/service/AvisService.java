package com.firstapp.courvoiturage.book.service;
import com.firstapp.courvoiturage.book.DTO.AvisTrajetDto;
import com.firstapp.courvoiturage.book.DTO.AvisCreateDto;
import com.firstapp.courvoiturage.book.DTO.AvisDto;
import com.firstapp.courvoiturage.book.DTO.AvisUpdateDto;
import com.firstapp.courvoiturage.book.entity.Avis;
import com.firstapp.courvoiturage.book.entity.Trajet;
import com.firstapp.courvoiturage.book.entity.TypeNotification;
import com.firstapp.courvoiturage.book.entity.Utilisateur;
import com.firstapp.courvoiturage.book.mapper.AvisMapper;
import com.firstapp.courvoiturage.book.repository.AvisRepository;
import com.firstapp.courvoiturage.book.repository.TrajetRepository;
import com.firstapp.courvoiturage.book.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AvisService {

    private final AvisRepository avisRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final TrajetRepository trajetRepository;
    private final AvisMapper avisMapper;
    private final NotificationService notificationService;

    @Transactional
    public AvisDto creerAvis(AvisCreateDto dto) {
        if (dto.getAuteurId().equals(dto.getDestinataireId())) {
            throw new RuntimeException("Vous ne pouvez pas vous noter vous-même.");
        }

        Utilisateur auteur = utilisateurRepository.findById(dto.getAuteurId())
                .orElseThrow(() -> new RuntimeException("Auteur introuvable."));

        Utilisateur destinataire = utilisateurRepository.findById(dto.getDestinataireId())
                .orElseThrow(() -> new RuntimeException("Destinataire introuvable."));

        Trajet trajet = null;
        if (dto.getTrajetId() != null) {
            trajet = trajetRepository.findById(dto.getTrajetId()).orElse(null);
        }

        // Détermine si le destinataire de l'avis était le CONDUCTEUR de ce trajet
        boolean destinataireEstConducteur = trajet != null
                && trajet.getConducteur() != null
                && trajet.getConducteur().getId().equals(destinataire.getId());

        // Cherche un avis existant pour ce trio auteur/trajet/destinataire
        Avis avisExistant = dto.getTrajetId() != null
                ? avisRepository.findByAuteurIdAndTrajetIdAndDestinataireId(
                        dto.getAuteurId(), dto.getTrajetId(), dto.getDestinataireId())
                .orElse(null)
                : null;

        if (avisExistant != null) {
            // MODIFICATION d'un avis existant
            int ancienneNote = avisExistant.getNote();

            avisExistant.setNote(dto.getNote());
            avisExistant.setCommentaire(dto.getCommentaire());
            appliquerCriteres(avisExistant, dto);
            avisExistant.setDateAvis(LocalDateTime.now());

            Avis saved = avisRepository.save(avisExistant);

            recalculerNoteMoyenneModification(destinataire, ancienneNote, dto.getNote(), destinataireEstConducteur);

            return avisMapper.toDto(saved);
        }

        // CRÉATION d'un nouvel avis
        Avis avis = new Avis();
        avis.setAuteur(auteur);
        avis.setDestinataire(destinataire);
        avis.setTrajet(trajet);
        avis.setNote(dto.getNote());
        avis.setCommentaire(dto.getCommentaire());
        appliquerCriteres(avis, dto);
        avis.setDateAvis(LocalDateTime.now());

        Avis saved = avisRepository.save(avis);

        recalculerNoteMoyenne(destinataire, dto.getNote(), destinataireEstConducteur);

        String message = auteur.getPrenom() + " " + auteur.getNom()
                + " vous a laissé un avis (" + dto.getNote() + "/5)"
                + (trajet != null ? " pour le trajet " + trajet.getVilleDepart() + " → " + trajet.getVilleArrivee() : "") + ".";

        notificationService.creerNotification(destinataire, trajet, TypeNotification.NOUVEL_AVIS_RECU, message);

        return avisMapper.toDto(saved);
    }

    /**
     * Recalcule la moyenne après un NOUVEL avis, en incrémentant
     * le bon compteur (conducteur ou passager) selon le rôle du destinataire.
     */
    private void recalculerNoteMoyenne(Utilisateur destinataire, int nouvelleNote, boolean estConducteur) {
        if (estConducteur) {
            double ancienneMoyenne = destinataire.getNoteMoyenneConducteur() != null
                    ? destinataire.getNoteMoyenneConducteur() : 0.0;
            int ancienNombre = destinataire.getNombreAvisConducteur() != null
                    ? destinataire.getNombreAvisConducteur() : 0;

            double nouvelleMoyenne = ((ancienneMoyenne * ancienNombre) + nouvelleNote) / (ancienNombre + 1);

            destinataire.setNoteMoyenneConducteur(Math.round(nouvelleMoyenne * 10.0) / 10.0);
            destinataire.setNombreAvisConducteur(ancienNombre + 1);
        } else {
            double ancienneMoyenne = destinataire.getNoteMoyennePassager() != null
                    ? destinataire.getNoteMoyennePassager() : 0.0;
            int ancienNombre = destinataire.getNombreAvisPassager() != null
                    ? destinataire.getNombreAvisPassager() : 0;

            double nouvelleMoyenne = ((ancienneMoyenne * ancienNombre) + nouvelleNote) / (ancienNombre + 1);

            destinataire.setNoteMoyennePassager(Math.round(nouvelleMoyenne * 10.0) / 10.0);
            destinataire.setNombreAvisPassager(ancienNombre + 1);
        }

        utilisateurRepository.save(destinataire);
    }

    /**
     * Recalcule la moyenne quand on MODIFIE une note existante
     * (le nombre d'avis ne change pas, seule la somme change).
     */
    private void recalculerNoteMoyenneModification(Utilisateur destinataire, int ancienneNote, int nouvelleNote, boolean estConducteur) {
        if (estConducteur) {
            double moyenneActuelle = destinataire.getNoteMoyenneConducteur() != null
                    ? destinataire.getNoteMoyenneConducteur() : 0.0;
            int nombreAvis = destinataire.getNombreAvisConducteur() != null
                    ? destinataire.getNombreAvisConducteur() : 0;

            if (nombreAvis == 0) {
                // sécurité, ne devrait pas arriver si un avis existait déjà
                destinataire.setNoteMoyenneConducteur((double) nouvelleNote);
                destinataire.setNombreAvisConducteur(1);
            } else {
                double sommeActuelle = moyenneActuelle * nombreAvis;
                double nouvelleSomme = sommeActuelle - ancienneNote + nouvelleNote;
                destinataire.setNoteMoyenneConducteur(Math.round((nouvelleSomme / nombreAvis) * 10.0) / 10.0);
            }
        } else {
            double moyenneActuelle = destinataire.getNoteMoyennePassager() != null
                    ? destinataire.getNoteMoyennePassager() : 0.0;
            int nombreAvis = destinataire.getNombreAvisPassager() != null
                    ? destinataire.getNombreAvisPassager() : 0;

            if (nombreAvis == 0) {
                destinataire.setNoteMoyennePassager((double) nouvelleNote);
                destinataire.setNombreAvisPassager(1);
            } else {
                double sommeActuelle = moyenneActuelle * nombreAvis;
                double nouvelleSomme = sommeActuelle - ancienneNote + nouvelleNote;
                destinataire.setNoteMoyennePassager(Math.round((nouvelleSomme / nombreAvis) * 10.0) / 10.0);
            }
        }

        utilisateurRepository.save(destinataire);
    }

    // ⭐ Critères détaillés (ponctualité, conduite, propreté) : chaque note est facultative
    private void appliquerCriteres(Avis avis, AvisCreateDto dto) {
        avis.setNotePonctualite(borner(dto.getNotePonctualite()));
        avis.setNoteConduite(borner(dto.getNoteConduite()));
        avis.setNoteProprete(borner(dto.getNoteProprete()));
    }

    private static Integer borner(Integer note) {
        if (note == null || note < 1) return null;
        return Math.min(note, 5);
    }

    /** Moyenne de chaque critère pour un conducteur (null si aucun avis détaillé). */
    public java.util.Map<String, Object> getCriteresConducteur(Long conducteurId) {
        List<Avis> avisRecus = avisRepository.findByDestinataireId(conducteurId).stream()
                .filter(a -> a.getTrajet() != null && a.getTrajet().getConducteur() != null
                        && a.getTrajet().getConducteur().getId().equals(conducteurId))
                .toList();
        java.util.Map<String, Object> r = new java.util.LinkedHashMap<>();
        r.put("ponctualite", moyenne(avisRecus.stream().map(Avis::getNotePonctualite).toList()));
        r.put("conduite", moyenne(avisRecus.stream().map(Avis::getNoteConduite).toList()));
        r.put("proprete", moyenne(avisRecus.stream().map(Avis::getNoteProprete).toList()));
        r.put("nombreAvis", avisRecus.size());
        return r;
    }

    private static Double moyenne(List<Integer> notes) {
        var valeurs = notes.stream().filter(java.util.Objects::nonNull).mapToInt(Integer::intValue).toArray();
        if (valeurs.length == 0) return null;
        return Math.round(java.util.Arrays.stream(valeurs).average().orElse(0) * 10.0) / 10.0;
    }

    public List<AvisDto> getAvisRecus(Long utilisateurId) {
        return avisRepository.findByDestinataireId(utilisateurId)
                .stream()
                .map(avisMapper::toDto)
                .toList();
    }

    /**
     * Avis reçus par un utilisateur uniquement en tant que CONDUCTEUR sur le trajet.
     */
    public List<AvisDto> getAvisRecusCommeConducteur(Long utilisateurId) {
        return avisRepository.findByDestinataireId(utilisateurId)
                .stream()
                .filter(a -> a.getTrajet() != null
                        && a.getTrajet().getConducteur() != null
                        && a.getTrajet().getConducteur().getId().equals(utilisateurId))
                .map(avisMapper::toDto)
                .toList();
    }
    @Transactional
    public AvisDto modifierAvis(Long avisId, AvisUpdateDto dto) {
        Avis avis = avisRepository.findById(avisId)
                .orElseThrow(() -> new RuntimeException("Avis introuvable."));

        Utilisateur destinataire = avis.getDestinataire();
        Trajet trajet = avis.getTrajet();

        boolean destinataireEstConducteur = trajet != null
                && trajet.getConducteur() != null
                && trajet.getConducteur().getId().equals(destinataire.getId());

        int ancienneNote = avis.getNote();

        avis.setNote(dto.getNote());
        avis.setCommentaire(dto.getCommentaire());
        avis.setNotePonctualite(borner(dto.getNotePonctualite()));
        avis.setNoteConduite(borner(dto.getNoteConduite()));
        avis.setNoteProprete(borner(dto.getNoteProprete()));
        avis.setDateAvis(LocalDateTime.now());

        Avis saved = avisRepository.save(avis);

        recalculerNoteMoyenneModification(destinataire, ancienneNote, dto.getNote(), destinataireEstConducteur);

        return avisMapper.toDto(saved);
    }
    /**
     * Avis laissés par les passagers sur un trajet (passager -> conducteur).
     * On garde uniquement les avis dont le destinataire est le conducteur du trajet.
     */
    @Transactional(readOnly = true)
    public List<AvisTrajetDto> getAvisPassagersDuTrajet(Long trajetId) {
        Trajet trajet = trajetRepository.findById(trajetId)
                .orElseThrow(() -> new RuntimeException("Trajet introuvable : " + trajetId));

        if (trajet.getConducteur() == null) {
            return List.of();
        }
        Long conducteurId = trajet.getConducteur().getId();

        return avisRepository.findByTrajetId(trajetId).stream()
                .filter(a -> a.getAuteur() != null
                        && a.getDestinataire() != null
                        && conducteurId.equals(a.getDestinataire().getId())
                        && !conducteurId.equals(a.getAuteur().getId()))
                .sorted((a, b) -> {
                    if (a.getDateAvis() == null) return 1;
                    if (b.getDateAvis() == null) return -1;
                    return b.getDateAvis().compareTo(a.getDateAvis()); // plus récents d'abord
                })
                .map(a -> AvisTrajetDto.builder()
                        .id(a.getId())
                        .auteurId(a.getAuteur().getId())
                        .auteurNom(a.getAuteur().getNom())
                        .auteurPrenom(a.getAuteur().getPrenom())
                        .auteurPhotoUrl(a.getAuteur().getPhotoUrl())
                        .note(a.getNote())
                        .commentaire(a.getCommentaire())
                        .dateAvis(a.getDateAvis())
                        .build())
                .toList();
    }

}