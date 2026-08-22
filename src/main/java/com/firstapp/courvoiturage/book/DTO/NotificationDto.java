package com.firstapp.courvoiturage.book.DTO;

import com.firstapp.courvoiturage.book.entity.Notification;
import com.firstapp.courvoiturage.book.entity.TypeNotification;

import java.time.LocalDateTime;

public record NotificationDto(
        Long id,
        Long destinataireId,
        Long trajetId,
        String villeDepart,
        String villeArrivee,
        Long conducteurId,
        TypeNotification type,
        Long reservationId,
        String message,
        boolean lu,
        LocalDateTime dateCreation
) {
    public static NotificationDto from(Notification n) {
        return new NotificationDto(
                n.getId(),
                n.getDestinataire() != null ? n.getDestinataire().getId() : null,
                n.getTrajet() != null ? n.getTrajet().getId() : null,
                n.getTrajet() != null ? n.getTrajet().getVilleDepart() : null,
                n.getTrajet() != null ? n.getTrajet().getVilleArrivee() : null,
                n.getTrajet() != null && n.getTrajet().getConducteur() != null
                        ? n.getTrajet().getConducteur().getId() : null,
                n.getType(),
                n.getReservationId(),
                n.getMessage(),
                n.isLu(),
                n.getDateCreation()
        );
    }
}