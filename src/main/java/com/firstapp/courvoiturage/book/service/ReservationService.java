package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.DTO.ReservationDto;
import com.firstapp.courvoiturage.book.entity.*;
import com.firstapp.courvoiturage.book.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReservationService {
    private final AvisRepository avisRepository;
private final GroupeService groupeService;
    private final ReservationRepository reservationRepository;

    private final TrajetRepository trajetRepository;

    private final UtilisateurRepository utilisateurRepository;
    private final NotificationRepository notificationRepository;
    private final TrajetService trajetService;
    private final NotificationService notificationService;
    @Transactional
    public Reservation createReservation(Long passagerId, Long trajetId, int nombrePlaces,
                                         Double latDepartPassager, Double lngDepartPassager,
                                         Double latArriveePassager, Double lngArriveePassager,
                                         String lieuDepartTexte, String lieuArriveeTexte) {
        Trajet trajet = trajetRepository.findById(trajetId)
                .orElseThrow(() -> new RuntimeException("Trajet introuvable"));

        Utilisateur passager = utilisateurRepository.findById(passagerId)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable"));

        if (trajet.getPlacesDisponibles() < nombrePlaces) {
            throw new RuntimeException("Pas assez de places disponibles pour ce trajet !");
        }

        // 👩 Trajet réservé aux femmes
        if (Boolean.TRUE.equals(trajet.getFemmesUniquement())
                && passager.getGenre() != com.firstapp.courvoiturage.book.entity.Genre.FEMME) {
            throw new RuntimeException("Ce trajet est réservé aux femmes.");
        }

        double latDepart = (latDepartPassager != null) ? latDepartPassager : trajet.getLatDepart();
        double lngDepart = (lngDepartPassager != null) ? lngDepartPassager : trajet.getLngDepart();
        double latArrivee = (latArriveePassager != null) ? latArriveePassager : trajet.getLatArrivee();
        double lngArrivee = (lngArriveePassager != null) ? lngArriveePassager : trajet.getLngArrivee();

        BigDecimal prixUnitaire = trajetService.calculerPrixSegment(
                trajetId, latDepart, lngDepart, latArrivee, lngArrivee);
        BigDecimal prixTotal = prixUnitaire.multiply(BigDecimal.valueOf(nombrePlaces));

        // 👇 Noms affichables : ceux fournis par le passager, sinon les villes du trajet complet
        String lieuDepartAffiche = (lieuDepartTexte != null && !lieuDepartTexte.isBlank())
                ? lieuDepartTexte : trajet.getVilleDepart();
        String lieuArriveeAffiche = (lieuArriveeTexte != null && !lieuArriveeTexte.isBlank())
                ? lieuArriveeTexte : trajet.getVilleArrivee();

        Reservation reservation = new Reservation();
        reservation.setPassager(passager);
        reservation.setTrajet(trajet);
        reservation.setNombrePlaces(nombrePlaces);
        reservation.setStatut(StatutReservation.EN_ATTENTE);
        reservation.setDateReservation(LocalDateTime.now());
        reservation.setPrix(prixTotal);

        Reservation saved = reservationRepository.save(reservation);

        if (trajet.getConducteur() != null) {
            // 👇 Message enrichi : nom du demandeur + segment précis + confirmation "sur votre chemin"
            String message = passager.getPrenom() + " " + passager.getNom() +
                    " a demandé " + nombrePlaces + " place(s) sur votre trajet " +
                    trajet.getVilleDepart() + " → " + trajet.getVilleArrivee() +
                    " (de " + lieuDepartAffiche + " à " + lieuArriveeAffiche + ", sur votre chemin)" +
                    " pour " + prixTotal + " DT" + fiabilite(passager);

            Notification notif = new Notification();
            notif.setDestinataire(trajet.getConducteur());
            notif.setTrajet(trajet);
            notif.setReservationId(saved.getId());
            notif.setType(TypeNotification.RESERVATION_DEMANDE);
            notif.setMessage(message);
            notif.setLu(false);
            notif.setDateCreation(LocalDateTime.now());
            notificationRepository.save(notif);
        }

        return saved;
    }

    public List<Reservation> getReservationsByTrajet(Long trajetId) {
        annulerReservationsNonRepondues();
        return reservationRepository.findByTrajetId(trajetId);
    }

    @Transactional
    public void supprimerReservation(Long reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new RuntimeException("Réservation introuvable"));

        Trajet trajet = reservation.getTrajet();
        if (reservation.getStatut() == StatutReservation.CONFIRME) {
            trajet.setPlacesDisponibles(trajet.getPlacesDisponibles() + reservation.getNombrePlaces());
            trajetRepository.save(trajet);
        }

        notificationRepository.deleteByReservationIdAndType(reservationId, TypeNotification.RESERVATION_DEMANDE);

        reservationRepository.delete(reservation);
    }

    @Transactional
    public Reservation confirmerReservation(Long reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new RuntimeException("Réservation introuvable"));
        // 🔁 Abonnement : on confirme aussi les autres dates encore en attente (s'il reste de la place)
        for (Reservation autre : autresDatesEnAttente(reservation)) {
            Trajet t = autre.getTrajet();
            if (t.getPlacesDisponibles() < autre.getNombrePlaces()) continue;
            autre.setStatut(StatutReservation.CONFIRME);
            reservationRepository.save(autre);
            t.setPlacesDisponibles(t.getPlacesDisponibles() - autre.getNombrePlaces());
            if (t.getPlacesDisponibles() == 0) t.setStatut(StatutTrajet.COMPLET);
            trajetRepository.save(t);
            groupeService.ajouterMembre(t.getId(), autre.getPassager().getId());
        }

        reservation.setStatut(StatutReservation.CONFIRME);
        Reservation saved = reservationRepository.save(reservation);

        Trajet trajet = reservation.getTrajet();
        if (trajet.getPlacesDisponibles() < reservation.getNombrePlaces()) {
            throw new RuntimeException("Plus assez de places disponibles pour confirmer.");
        }
        trajet.setPlacesDisponibles(trajet.getPlacesDisponibles() - reservation.getNombrePlaces());
        if (trajet.getPlacesDisponibles() == 0) {
            trajet.setStatut(StatutTrajet.COMPLET);
        }
        trajetRepository.save(trajet);

        notificationRepository.deleteByReservationIdAndType(reservationId, TypeNotification.RESERVATION_DEMANDE);

        String message = "Votre réservation apour le trajet " +
                trajet.getVilleDepart() + " → " +
                trajet.getVilleArrivee() +
                " a été confirmée !";

        Notification notif = new Notification();
        notif.setDestinataire(reservation.getPassager());
        notif.setTrajet(trajet);
        notif.setType(TypeNotification.RESERVATION_CONFIRMEE);
        notif.setReservationId(saved.getId());
        notif.setMessage(message);
        notif.setLu(false);
        notif.setDateCreation(LocalDateTime.now());
        notificationRepository.save(notif);
        groupeService.ajouterMembre(
                reservation.getTrajet().getId(),
                reservation.getPassager().getId()
        );

        return reservation;
    }

    @Transactional
    public Reservation refuserReservation(Long reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new RuntimeException("Réservation introuvable"));
        // 🔁 Abonnement : les autres dates en attente sont refusées aussi (elles n'avaient pas encore pris de place)
        for (Reservation autre : autresDatesEnAttente(reservation)) {
            autre.setStatut(StatutReservation.ANNULE);
            reservationRepository.save(autre);
        }

        Trajet trajet = reservation.getTrajet();
        // Une demande en attente n'avait pas encore pris de place : on ne rend des places que si elle était confirmée
        if (reservation.getStatut() == StatutReservation.CONFIRME) {
            trajet.setPlacesDisponibles(trajet.getPlacesDisponibles() + reservation.getNombrePlaces());
            if (trajet.getStatut() == StatutTrajet.COMPLET) trajet.setStatut(StatutTrajet.DISPONIBLE);
            trajetRepository.save(trajet);
        }

        reservation.setStatut(StatutReservation.ANNULE);
        reservationRepository.save(reservation);

        notificationRepository.deleteByReservationIdAndType(reservationId, TypeNotification.RESERVATION_DEMANDE);

        String message = "Votre réservation pour le trajet " +
                trajet.getVilleDepart() + " → " +
                trajet.getVilleArrivee() +
                " a été refusée.";

        Notification notif = new Notification();
        notif.setDestinataire(reservation.getPassager());
        notif.setTrajet(trajet);
        notif.setType(TypeNotification.TRAJET_ANNULE);
        notif.setMessage(message);
        notif.setLu(false);
        notif.setDateCreation(LocalDateTime.now());
        notificationRepository.save(notif);

        return reservation;
    }

    public List<Reservation> getReservationsByPassager(Long passagerId) {
        annulerReservationsNonRepondues();
        terminerReservationsEtDemanderAvis(passagerId);
        return reservationRepository.findByPassagerId(passagerId);
    }

    /**
     * 👇 NOUVEAU — version DTO, à utiliser côté contrôleur pour éviter
     * tout problème de sérialisation circulaire JPA (Trajet/Avis/Notification/...).
     */
    @Transactional
    public List<ReservationDto> getReservationsByPassagerDto(Long passagerId) {
        annulerReservationsNonRepondues();
        terminerReservationsEtDemanderAvis(passagerId);

        return reservationRepository.findByPassagerId(passagerId)
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    private ReservationDto toDto(Reservation r) {
        Trajet trajet = r.getTrajet();
        Utilisateur conducteur = (trajet != null) ? trajet.getConducteur() : null;

        ReservationDto.ReservationDtoBuilder builder = ReservationDto.builder()
                .id(r.getId())
                .nombrePlaces(r.getNombrePlaces())
                .statut(r.getStatut())
                .dateReservation(r.getDateReservation())
                .annulePourNonReponse(r.isAnnulePourNonReponse())
                .trajetId(trajet != null ? trajet.getId() : null)
                .villeDepart(trajet != null ? trajet.getVilleDepart() : null)
                .villeArrivee(trajet != null ? trajet.getVilleArrivee() : null)
                .dateDepart(trajet != null ? trajet.getDateDepart() : null)
                .prix(r.getPrix())
                .conducteurId(conducteur != null ? conducteur.getId() : null)
                .conducteurNom(conducteur != null ? conducteur.getNom() : null)
                .conducteurPrenom(conducteur != null ? conducteur.getPrenom() : null)
                .abonnementId(r.getAbonnementId())
                .codeEmbarquement(r.getStatut() == StatutReservation.CONFIRME ? codeEmbarquement(r) : null)
                .embarque(Boolean.TRUE.equals(r.getEmbarque()))
                .absent(Boolean.TRUE.equals(r.getAbsent()));

        // 👇 AJOUTÉ — cherche l'avis existant écrit par ce passager, sur ce conducteur, pour ce trajet
        if (r.getStatut() == StatutReservation.TERMINE && trajet != null && conducteur != null) {
            avisRepository.findByAuteurIdAndDestinataireIdAndTrajetId(
                    r.getPassager().getId(),
                    conducteur.getId(),
                    trajet.getId()
            ).ifPresent(avis -> {
                builder.avisId(avis.getId());
                builder.avisNote(avis.getNote());
                builder.avisCommentaire(avis.getCommentaire());
            });
        }

        return builder.build();
    }
    /**
     * ✅ AJOUTÉ
     * Pour un passager donné : toute réservation CONFIRME dont le trajet est déjà
     * terminé (dateDepart déjà passée) est marquée TERMINE, et une notification
     * "AVIS_A_DONNER" est envoyée au passager pour lui demander de noter le trajet.
     * Le champ avisDemande sert d'anti-doublon (on ne notifie qu'une seule fois).
     */
    @Transactional
    public void terminerReservationsEtDemanderAvis(Long passagerId) {
        List<Reservation> reservations = reservationRepository.findByPassagerId(passagerId);

        for (Reservation reservation : reservations) {
            if (reservation.getStatut() != StatutReservation.CONFIRME) {
                continue;
            }
            if (reservation.isAvisDemande()) {
                continue;
            }

            Trajet trajet = reservation.getTrajet();
            if (trajet == null || trajet.getDateDepart() == null) {
                continue;
            }

            boolean trajetTermine = trajet.getDateDepart().isBefore(LocalDateTime.now());
            if (!trajetTermine) {
                continue;
            }

            reservation.setStatut(StatutReservation.TERMINE);
            reservation.setAvisDemande(true);
            reservationRepository.save(reservation);

            String message = "Votre trajet " + trajet.getVilleDepart() + " → " + trajet.getVilleArrivee() +
                    " est terminé. Donnez votre avis sur le conducteur !";

            Notification notif = new Notification();
            notif.setDestinataire(reservation.getPassager());
            notif.setTrajet(trajet);
            notif.setReservationId(reservation.getId());
            notif.setType(TypeNotification.AVIS_A_DONNER);
            notif.setMessage(message);
            notif.setLu(false);
            notif.setDateCreation(LocalDateTime.now());
            notificationRepository.save(notif);
        }
    }

    /**
     * Annule automatiquement toute réservation encore EN_ATTENTE dont le trajet
     * a déjà démarré (dateDepart dans le passé) : ça veut dire que le conducteur
     * n'a jamais répondu (ni confirmé, ni refusé) avant le départ.
     */
    @Transactional
    public void annulerReservationsNonRepondues() {
        List<Reservation> expirees = reservationRepository
                .findByStatutAndTrajet_DateDepartBefore(StatutReservation.EN_ATTENTE, LocalDateTime.now());

        for (Reservation reservation : expirees) {
            Trajet trajet = reservation.getTrajet();

            reservation.setStatut(StatutReservation.ANNULE);
            reservation.setAnnulePourNonReponse(true);
            reservationRepository.save(reservation);

            notificationRepository.deleteByReservationIdAndType(
                    reservation.getId(), TypeNotification.RESERVATION_DEMANDE);

            String message = "Votre réservation pour le trajet " +
                    trajet.getVilleDepart() + " → " + trajet.getVilleArrivee() +
                    " a été annulée automatiquement : le conducteur n'a pas répondu avant le départ.";

            Notification notif = new Notification();
            notif.setDestinataire(reservation.getPassager());
            notif.setTrajet(trajet);
            notif.setReservationId(reservation.getId());
            notif.setType(TypeNotification.TRAJET_ANNULE);
            notif.setMessage(message);
            notif.setLu(false);
            notif.setDateCreation(LocalDateTime.now());
            notificationRepository.save(notif);
        }
    }

    /**
     * Permet à un passager d'annuler LUI-MÊME une réservation qui lui appartient,
     * uniquement si elle est encore EN_ATTENTE (pas déjà confirmée ou annulée).
     */
    @Transactional
    public void annulerReservationEnAttenteParPassager(Long passagerId, Long reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new RuntimeException("Réservation introuvable"));

        if (!reservation.getPassager().getId().equals(passagerId)) {
            throw new RuntimeException("Cette réservation ne vous appartient pas.");
        }

        if (reservation.getStatut() != StatutReservation.EN_ATTENTE) {
            throw new RuntimeException("Seule une réservation en attente peut être annulée ainsi.");
        }

        notificationRepository.deleteByReservationIdAndType(reservationId, TypeNotification.RESERVATION_DEMANDE);

        reservationRepository.delete(reservation);
    }

    /**
     * ↩️ Le passager annule une réservation (en attente OU confirmée, avant le départ).
     * La place est libérée tout de suite et le conducteur est prévenu.
     * Une réservation confirmée annulée compte dans le nombre d'annulations du passager.
     */
    @Transactional
    public void annulerParPassager(Long passagerId, Long reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new RuntimeException("Réservation introuvable"));
        if (!reservation.getPassager().getId().equals(passagerId)) {
            throw new RuntimeException("Cette réservation ne vous appartient pas.");
        }
        Trajet trajet = reservation.getTrajet();
        if (reservation.getStatut() == StatutReservation.EN_ATTENTE) {
            annulerReservationEnAttenteParPassager(passagerId, reservationId);
            return;
        }
        if (reservation.getStatut() != StatutReservation.CONFIRME) {
            throw new RuntimeException("Cette réservation ne peut plus être annulée.");
        }
        if (trajet.getDateDepart() != null && trajet.getDateDepart().isBefore(
                LocalDateTime.now(java.time.ZoneId.of("Africa/Tunis")))) {
            throw new RuntimeException("Le trajet a déjà commencé.");
        }

        // La place redevient disponible
        trajet.setPlacesDisponibles(trajet.getPlacesDisponibles() + reservation.getNombrePlaces());
        if (trajet.getStatut() == StatutTrajet.COMPLET) trajet.setStatut(StatutTrajet.DISPONIBLE);
        trajetRepository.save(trajet);
        reservation.setStatut(StatutReservation.ANNULE);
        reservationRepository.save(reservation);

        Utilisateur passager = reservation.getPassager();
        passager.setNombreAnnulations((passager.getNombreAnnulations() == null ? 0 : passager.getNombreAnnulations()) + 1);
        utilisateurRepository.save(passager);

        if (trajet.getConducteur() != null) {
            notificationService.creerNotification(trajet.getConducteur(), trajet, TypeNotification.RESERVATION_ANNULEE,
                    "↩️ " + passager.getPrenom() + " a annulé sa réservation (" + reservation.getNombrePlaces()
                            + " place(s)) pour " + trajet.getVilleDepart() + " → " + trajet.getVilleArrivee()
                            + ". La place est de nouveau disponible.");
        }
    }

    private static final java.time.ZoneId TUNIS = java.time.ZoneId.of("Africa/Tunis");
    private static final java.time.format.DateTimeFormatter JOUR =
            java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.FRENCH);

    /**
     * 🔁 Le passager réserve plusieurs dates d'un trajet régulier (ou toutes : « abonnement »).
     * Une seule demande est envoyée au conducteur ; en la confirmant, il confirme toutes les dates.
     */
    @Transactional
    public java.util.Map<String, Object> reserverSerie(Long passagerId, String serieId, java.util.List<Long> trajetIds,
                                                       boolean toutesLesDates, int nombrePlaces) {
        if (serieId == null || serieId.isBlank()) throw new RuntimeException("Trajet régulier introuvable.");
        if (nombrePlaces < 1) throw new RuntimeException("Nombre de places invalide.");
        Utilisateur passager = utilisateurRepository.findById(passagerId)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable"));

        java.util.List<Trajet> dates = trajetRepository
                .findBySerieIdAndDateDepartAfterOrderByDateDepartAsc(serieId, LocalDateTime.now(TUNIS));
        if (!toutesLesDates) {
            java.util.Set<Long> choisis = new java.util.HashSet<>(trajetIds == null ? java.util.List.of() : trajetIds);
            dates = dates.stream().filter(t -> choisis.contains(t.getId())).toList();
        }
        if (dates.isEmpty()) throw new RuntimeException("Choisissez au moins une date à venir.");

        String abonnementId = java.util.UUID.randomUUID().toString();
        java.util.List<String> reservees = new java.util.ArrayList<>();
        java.util.List<String> refusees = new java.util.ArrayList<>();
        Reservation premiere = null;
        BigDecimal total = BigDecimal.ZERO;

        for (Trajet t : dates) {
            String jour = t.getDateDepart().format(JOUR);
            if (t.getConducteur() != null && t.getConducteur().getId().equals(passagerId)) {
                refusees.add(jour + " (votre propre trajet)");
                continue;
            }
            if (t.getPlacesDisponibles() < nombrePlaces) {
                refusees.add(jour + " (complet)");
                continue;
            }
            if (Boolean.TRUE.equals(t.getFemmesUniquement()) && passager.getGenre() != Genre.FEMME) {
                throw new RuntimeException("Ce trajet est réservé aux femmes.");
            }
            BigDecimal prix = (t.getPrixParPlace() == null ? BigDecimal.ZERO : t.getPrixParPlace())
                    .multiply(BigDecimal.valueOf(nombrePlaces));
            Reservation r = new Reservation();
            r.setPassager(passager);
            r.setTrajet(t);
            r.setNombrePlaces(nombrePlaces);
            r.setStatut(StatutReservation.EN_ATTENTE);
            r.setDateReservation(LocalDateTime.now());
            r.setPrix(prix);
            r.setAbonnementId(abonnementId);
            r = reservationRepository.save(r);
            if (premiere == null) premiere = r;
            total = total.add(prix);
            reservees.add(jour);
        }
        if (premiere == null) throw new RuntimeException("Aucune des dates choisies n'est disponible.");

        // Une seule demande pour le conducteur
        Trajet t0 = premiere.getTrajet();
        if (t0.getConducteur() != null) {
            Notification notif = new Notification();
            notif.setDestinataire(t0.getConducteur());
            notif.setTrajet(t0);
            notif.setReservationId(premiere.getId());
            notif.setType(TypeNotification.RESERVATION_DEMANDE);
            notif.setMessage("🔁 " + passager.getPrenom() + " " + passager.getNom() + " demande " + nombrePlaces
                    + " place(s) pour " + reservees.size() + " date(s) de votre trajet régulier "
                    + t0.getVilleDepart() + " → " + t0.getVilleArrivee() + " : " + String.join(", ", reservees)
                    + " (" + total + " DT au total). Confirmer acceptera toutes ces dates." + fiabilite(passager));
            notif.setLu(false);
            notif.setDateCreation(LocalDateTime.now());
            notificationRepository.save(notif);
        }

        java.util.Map<String, Object> res = new java.util.LinkedHashMap<>();
        res.put("abonnementId", abonnementId);
        res.put("datesReservees", reservees);
        res.put("datesRefusees", refusees);
        res.put("total", total);
        return res;
    }

    /** Les autres réservations du même abonnement (sans celle donnée), encore en attente. */
    private java.util.List<Reservation> autresDatesEnAttente(Reservation r) {
        if (r.getAbonnementId() == null) return java.util.List.of();
        return reservationRepository.findByAbonnementId(r.getAbonnementId()).stream()
                .filter(x -> !x.getId().equals(r.getId()) && x.getStatut() == StatutReservation.EN_ATTENTE)
                .toList();
    }

    // ════════════ 🎫 Embarquement ════════════
    private static final String ALPHABET_CODE = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private final java.security.SecureRandom hasard = new java.security.SecureRandom();

    /** Code du billet, créé à la première demande. */
    @Transactional
    public String codeEmbarquement(Reservation r) {
        if (r.getCodeEmbarquement() == null) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 6; i++) sb.append(ALPHABET_CODE.charAt(hasard.nextInt(ALPHABET_CODE.length())));
            r.setCodeEmbarquement(sb.toString());
            reservationRepository.save(r);
        }
        return r.getCodeEmbarquement();
    }

    private Trajet trajetDuConducteur(Long conducteurId, Long trajetId) {
        Trajet t = trajetRepository.findById(trajetId).orElseThrow(() -> new RuntimeException("Trajet introuvable"));
        if (t.getConducteur() == null || !t.getConducteur().getId().equals(conducteurId)) {
            throw new RuntimeException("Ce trajet ne vous appartient pas.");
        }
        return t;
    }

    /** Liste des passagers confirmés pour l'écran d'embarquement du conducteur. */
    public java.util.List<java.util.Map<String, Object>> listeEmbarquement(Long conducteurId, Long trajetId) {
        trajetDuConducteur(conducteurId, trajetId);
        return reservationRepository.findByTrajetId(trajetId).stream()
                .filter(r -> r.getStatut() == StatutReservation.CONFIRME || r.getStatut() == StatutReservation.TERMINE)
                .map(r -> {
                    java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
                    m.put("reservationId", r.getId());
                    m.put("passagerId", r.getPassager().getId());
                    m.put("passagerNote", r.getPassager().getNoteMoyennePassager());
                    m.put("passagerNombreAvis", r.getPassager().getNombreAvisPassager());
                    m.put("passagerAbsences", r.getPassager().getNombreAbsences() == null ? 0 : r.getPassager().getNombreAbsences());
                    m.put("dejaNote", r.getTrajet().getConducteur() != null && avisRepository
                            .findByAuteurIdAndDestinataireIdAndTrajetId(r.getTrajet().getConducteur().getId(), r.getPassager().getId(), trajetId)
                            .isPresent());
                    m.put("trajetCommence", r.getTrajet().getDateDepart() != null
                            && !LocalDateTime.now(TUNIS).isBefore(r.getTrajet().getDateDepart()));
                    m.put("passagerPrenom", r.getPassager().getPrenom());
                    m.put("passagerNom", r.getPassager().getNom());
                    m.put("passagerTelephone", r.getPassager().getTelephone());
                    m.put("nombrePlaces", r.getNombrePlaces());
                    m.put("embarque", Boolean.TRUE.equals(r.getEmbarque()));
                    m.put("absent", Boolean.TRUE.equals(r.getAbsent()));
                    return m;
                }).toList();
    }

    /** Le conducteur saisit (ou scanne) le code du billet : le passager est marqué « monté ». */
    @Transactional
    public java.util.Map<String, Object> validerCode(Long conducteurId, Long trajetId, String code) {
        trajetDuConducteur(conducteurId, trajetId);
        String c = code == null ? "" : code.trim().toUpperCase(java.util.Locale.ROOT);
        Reservation r = reservationRepository.findByTrajetId(trajetId).stream()
                .filter(x -> x.getStatut() == StatutReservation.CONFIRME && c.equals(x.getCodeEmbarquement()))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Code inconnu pour ce trajet. Vérifiez le billet du passager."));
        r.setEmbarque(true);
        r.setAbsent(false);
        reservationRepository.save(r);
        return java.util.Map.of("passager", r.getPassager().getPrenom() + " " + r.getPassager().getNom(),
                "nombrePlaces", r.getNombrePlaces());
    }

    /** Marquage manuel : monté, ou absent (à partir de l'heure de départ). */
    @Transactional
    public void marquerPresence(Long conducteurId, Long reservationId, boolean present) {
        Reservation r = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new RuntimeException("Réservation introuvable"));
        Trajet t = trajetDuConducteur(conducteurId, r.getTrajet().getId());
        if (r.getStatut() != StatutReservation.CONFIRME && r.getStatut() != StatutReservation.TERMINE) {
            throw new RuntimeException("Cette réservation n'est pas confirmée.");
        }
        if (present) {
            r.setEmbarque(true);
            if (Boolean.TRUE.equals(r.getAbsent())) {
                r.setAbsent(false);
                Utilisateur p = r.getPassager();
                p.setNombreAbsences(Math.max(0, (p.getNombreAbsences() == null ? 0 : p.getNombreAbsences()) - 1));
                utilisateurRepository.save(p);
            }
            reservationRepository.save(r);
            return;
        }
        if (t.getDateDepart() != null && LocalDateTime.now(TUNIS).isBefore(t.getDateDepart())) {
            throw new RuntimeException("Vous pourrez marquer un passager absent à partir de l'heure de départ.");
        }
        if (Boolean.TRUE.equals(r.getAbsent())) return;
        r.setAbsent(true);
        r.setEmbarque(false);
        reservationRepository.save(r);
        Utilisateur p = r.getPassager();
        p.setNombreAbsences((p.getNombreAbsences() == null ? 0 : p.getNombreAbsences()) + 1);
        utilisateurRepository.save(p);
        notificationService.creerNotification(p, t, TypeNotification.TRAJET_MODIFIE,
                "⚠️ Le conducteur vous a marqué absent pour " + t.getVilleDepart() + " → " + t.getVilleArrivee()
                        + ". Si c'est une erreur, contactez-le. Pensez à annuler à l'avance si vous ne pouvez pas venir.");
    }

    /** « · ⭐ 4,6 (8 avis) · 1 absence » : aide le conducteur à accepter une demande. */
    private static String fiabilite(Utilisateur p) {
        StringBuilder sb = new StringBuilder();
        int avis = p.getNombreAvisPassager() == null ? 0 : p.getNombreAvisPassager();
        if (avis > 0) sb.append(" · ⭐ ").append(p.getNoteMoyennePassager()).append(" (").append(avis).append(" avis)");
        else sb.append(" · nouveau passager");
        int absences = p.getNombreAbsences() == null ? 0 : p.getNombreAbsences();
        if (absences > 0) sb.append(" · ").append(absences).append(absences > 1 ? " absences" : " absence");
        return sb.toString();
    }
}
