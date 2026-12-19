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
            String url = type == TypeNotification.NOUVEAU_MESSAGE ? "/messanger" : "/home";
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
    @Scheduled(cron = "0 0 7 * * *")
    public void notifierTrajetsAujourdhui() {
        LocalDate aujourdHui = LocalDate.now();
        LocalDateTime debutJournee = aujourdHui.atStartOfDay();
        LocalDateTime finJournee = aujourdHui.atTime(23, 59, 59);

        List<Trajet> trajetsAujourdhui = trajetRepository.findByDateDepartBetween(debutJournee, finJournee);

        for (Trajet trajet : trajetsAujourdhui) {
            List<Reservation> reservations = reservationRepository.findByTrajetId(trajet.getId());

            for (Reservation reservation : reservations) {
                if (!"CONFIRME".equals(reservation.getStatut())) {
                    continue;
                }

                Utilisateur passager = reservation.getPassager();

                // ✅ on saute si blocage entre le passager et le conducteur du trajet
                if (trajet.getConducteur() != null
                        && blacklistService.estBloqueDansUnSens(passager.getId(), trajet.getConducteur().getId())) {
                    continue;
                }

                Notification notif = new Notification();
                notif.setDestinataire(passager);
                notif.setTrajet(trajet);
                notif.setType(TypeNotification.TRAJET_AUJOURD_HUI);
                notif.setMessage("Votre trajet " + trajet.getVilleDepart() + " → " + trajet.getVilleArrivee()
                        + " est prévu aujourd'hui.");
                notif.setLu(false);
                notif.setDateCreation(LocalDateTime.now());

                notificationRepository.save(notif);
            }
        }
    }
    public void declencherManuellement() {
        notifierTrajetsAujourdhui();
    }

    @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public void traiterTrajetsTermines() {
        LocalDateTime maintenant = LocalDateTime.now();

        List<Trajet> trajetsATerminer = trajetRepository.findTrajetsATerminer(maintenant);

        for (Trajet trajet : trajetsATerminer) {

            trajet.setStatut(StatutTrajet.TERMINE);
            trajetRepository.save(trajet);

            List<Reservation> reservations = reservationRepository.findByTrajetId(trajet.getId());

            for (Reservation reservation : reservations) {

                if (!"CONFIRME".equals(reservation.getStatut())) continue;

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

                Notification notif = new Notification();
                notif.setDestinataire(passager);
                notif.setTrajet(trajet);
                notif.setType(TypeNotification.AVIS_A_DONNER);
                notif.setMessage(
                        "Votre trajet " + trajet.getVilleDepart()
                                + " → " + trajet.getVilleArrivee()
                                + " est terminé. N'oubliez pas de noter le conducteur !"
                );
                notif.setLu(false);
                notif.setDateCreation(LocalDateTime.now());
                notificationRepository.save(notif);
            }
        }
    }

}