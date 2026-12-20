package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.DTO.NotificationCreateDto;
import com.firstapp.courvoiturage.book.entity.*;
import com.firstapp.courvoiturage.book.repository.NotificationRepository;
import com.firstapp.courvoiturage.book.repository.ReservationRepository;
import com.firstapp.courvoiturage.book.repository.TrajetRepository;
import com.firstapp.courvoiturage.book.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {
    private final TrajetRepository trajetRepository;

    private final UtilisateurRepository utilisateurRepository;

    private final NotificationRepository notificationRepository;
    private final ReservationRepository reservationRepository;
    private final BlacklistService blacklistService;
    private final WebPushService webPushService;

    public void creerNotification(Utilisateur destinataire, Trajet trajet, TypeNotification type, String message) {
        Notification notif = new Notification();
        notif.setDestinataire(destinataire);
        notif.setTrajet(trajet);
        notif.setType(type);
        notif.setMessage(message);
        notif.setLu(false);
        notif.setDateCreation(LocalDateTime.now());
        notificationRepository.save(notif);

        // 🔔 Notification push sur le téléphone (seulement si l'app n'est pas ouverte)
        if (destinataire != null) {
            // Un toucher sur la notification ouvre directement le trajet concerné
            String url = type == TypeNotification.NOUVEAU_MESSAGE ? "/messanger"
                    : trajet != null && trajet.getId() != null ? "/home?trajet=" + trajet.getId()
                    : "/home";
            webPushService.envoyerSiHorsLigne(destinataire.getId(), "Courvoiturage", message, url);
        }
    }

    public List<Notification> getNotificationsByUtilisateur(Long utilisateurId) {
        return notificationRepository.findByDestinataireIdOrderByDateCreationDesc(utilisateurId);
    }

    public List<Notification> getNotificationsNonLues(Long utilisateurId) {
        return notificationRepository.findByDestinataireIdAndLuOrderByDateCreationDesc(utilisateurId, false);
    }

    // ✅ MODIFIÉ — idempotent : si la notification n'existe plus (déjà supprimée),
    // on ne lève plus d'exception. Le front demandait juste à "fermer" cette notif,
    // donc si elle est déjà absente, il n'y a rien à faire : ce n'est pas une erreur.
    public void marquerCommeLue(Long notificationId) {
        Notification notif = notificationRepository.findById(notificationId).orElse(null);
        if (notif == null) {
            return; // rien à marquer, déjà supprimée : pas une erreur
        }
        notif.setLu(true);
        // ✅ NE PAS toucher notif.setType() ici
        notificationRepository.save(notif);
    }

    public Notification creerNotificationDto(NotificationCreateDto dto) {
        Utilisateur destinataire = utilisateurRepository.findById(dto.getDestinataireId())
                .orElseThrow(() -> new RuntimeException("Destinataire introuvable."));

        Trajet trajet = null;
        if (dto.getTrajetId() != null) {
            trajet = trajetRepository.findById(dto.getTrajetId()).orElse(null);
        }

        // ✅ Blocage : si le conducteur du trajet est bloqué par le destinataire (ou inversement),
        // on n'envoie pas la notification.
        if (trajet != null && trajet.getConducteur() != null
                && blacklistService.estBloqueDansUnSens(destinataire.getId(), trajet.getConducteur().getId())) {
            throw new RuntimeException("Notification bloquée : relation dans la liste noire.");
        }

        Notification notif = new Notification();
        notif.setDestinataire(destinataire);
        notif.setTrajet(trajet);
        notif.setType(dto.getType());
        notif.setMessage(dto.getMessage());
        notif.setLu(false);
        notif.setDateCreation(LocalDateTime.now());

        Notification enregistree = notificationRepository.save(notif);
        // 🔔 Push sur le téléphone (si l'app n'est pas ouverte)
        webPushService.envoyerSiHorsLigne(destinataire.getId(), "Courvoiturage", dto.getMessage(), "/home");
        return enregistree;
    }
    public Notification confirmerNotification(Long notificationId) {
        Notification notif = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new RuntimeException("Notification introuvable."));

        // ✅ Change le type uniquement ici (quand conducteur accepte)
        notif.setType(TypeNotification.RESERVATION_CONFIRMEE);
        notif.setLu(true);
        return notificationRepository.save(notif);
    }

    public void supprimerNotification(Long notificationId) {
        if (!notificationRepository.existsById(notificationId)) {
            throw new RuntimeException("Notification introuvable.");
        }
        notificationRepository.deleteById(notificationId);
    }
    /** Les horaires des trajets sont saisis en heure tunisienne ; le serveur, lui, tourne en UTC. */
    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");

    @Scheduled(cron = "0 0 7 * * *", zone = "Africa/Tunis")
    public void notifierTrajetsAujourdhui() {
        LocalDate aujourdHui = LocalDate.now(TUNIS);
        LocalDateTime debutJournee = aujourdHui.atStartOfDay();
        LocalDateTime finJournee = aujourdHui.atTime(23, 59, 59);

        List<Trajet> trajetsAujourdhui = trajetRepository.findByDateDepartBetween(debutJournee, finJournee);

        for (Trajet trajet : trajetsAujourdhui) {
            List<Reservation> reservations = reservationRepository.findByTrajetId(trajet.getId());

            for (Reservation reservation : reservations) {
                if (reservation.getStatut() != StatutReservation.CONFIRME) {
                    continue;
                }

                Utilisateur passager = reservation.getPassager();

                // ✅ on saute si blocage entre le passager et le conducteur du trajet
                if (trajet.getConducteur() != null
                        && blacklistService.estBloqueDansUnSens(passager.getId(), trajet.getConducteur().getId())) {
                    continue;
                }

                String heure = trajet.getDateDepart() != null
                        ? " à " + trajet.getDateDepart().toLocalTime().toString().substring(0, 5) : "";
                creerNotification(passager, trajet, TypeNotification.TRAJET_AUJOURD_HUI,
                        "🚗 Aujourd'hui" + heure + " : votre trajet " + trajet.getVilleDepart()
                                + " → " + trajet.getVilleArrivee() + lieuRdv(trajet) + ".");
            }
        }
    }
    public void declencherManuellement() {
        notifierTrajetsAujourdhui();
    }

    /**
     * ⏰ Rappel 1 h avant le départ (toutes les 10 minutes) :
     * aux passagers confirmés (avec lieu de rendez-vous et téléphone du conducteur) et au conducteur.
     */
    @Scheduled(cron = "0 */10 * * * *", zone = "Africa/Tunis")
    @Transactional
    public void rappelUneHeureAvant() {
        LocalDateTime maintenant = LocalDateTime.now(TUNIS);
        List<Trajet> trajets = trajetRepository.findByDateDepartBetween(maintenant.plusMinutes(50), maintenant.plusMinutes(60));
        for (Trajet trajet : trajets) {
            Utilisateur conducteur = trajet.getConducteur();
            String itineraire = trajet.getVilleDepart() + " → " + trajet.getVilleArrivee();
            String heure = trajet.getDateDepart().toLocalTime().toString().substring(0, 5);
            int passagers = 0;
            for (Reservation reservation : reservationRepository.findByTrajetId(trajet.getId())) {
                if (reservation.getStatut() != StatutReservation.CONFIRME) continue;
                Utilisateur passager = reservation.getPassager();
                passagers += Math.max(1, reservation.getNombrePlaces());
                if (notificationRepository.existsByDestinataireIdAndTrajetIdAndType(
                        passager.getId(), trajet.getId(), TypeNotification.RAPPEL_DEPART)) continue;
                String tel = conducteur != null && conducteur.getTelephone() != null && !conducteur.getTelephone().isBlank()
                        ? " Conducteur : " + conducteur.getPrenom() + " (" + conducteur.getTelephone() + ")." : "";
                creerNotification(passager, trajet, TypeNotification.RAPPEL_DEPART,
                        "⏰ Départ dans 1 h (" + heure + ") : " + itineraire + lieuRdv(trajet) + "." + tel);
            }
            if (conducteur != null && passagers > 0 && !notificationRepository.existsByDestinataireIdAndTrajetIdAndType(
                    conducteur.getId(), trajet.getId(), TypeNotification.RAPPEL_DEPART)) {
                creerNotification(conducteur, trajet, TypeNotification.RAPPEL_DEPART,
                        "⏰ Départ dans 1 h (" + heure + ") : " + itineraire + " avec " + passagers
                                + " passager(s). Pensez à démarrer le trajet pour partager votre position.");
            }
        }
    }

    private static String lieuRdv(Trajet t) {
        return t.getLieuRendezVous() != null && !t.getLieuRendezVous().isBlank()
                ? " — rendez-vous : " + t.getLieuRendezVous() : "";
    }

    @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public void traiterTrajetsTermines() {
        LocalDateTime maintenant = LocalDateTime.now(TUNIS);

        List<Trajet> trajetsATerminer = trajetRepository.findTrajetsATerminer(maintenant);

        for (Trajet trajet : trajetsATerminer) {

            trajet.setStatut(StatutTrajet.TERMINE);
            trajetRepository.save(trajet);

            List<Reservation> reservations = reservationRepository.findByTrajetId(trajet.getId());

            for (Reservation reservation : reservations) {

                if (reservation.getStatut() != StatutReservation.CONFIRME) continue;

                Utilisateur passager = reservation.getPassager();

                // ✅ on saute si blocage entre le passager et le conducteur du trajet
                if (trajet.getConducteur() != null
                        && blacklistService.estBloqueDansUnSens(passager.getId(), trajet.getConducteur().getId())) {
                    continue;
                }

                boolean dejaNotifie = notificationRepository
                        .existsByDestinataireIdAndTrajetIdAndType(
                                passager.getId(),
                                trajet.getId(),
                                TypeNotification.AVIS_A_DONNER
                        );

                if (dejaNotifie) continue;

                creerNotification(passager, trajet, TypeNotification.AVIS_A_DONNER,
                        "Votre trajet " + trajet.getVilleDepart() + " → " + trajet.getVilleArrivee()
                                + " est terminé. N'oubliez pas de noter le conducteur !");
            }
        }
    }

}