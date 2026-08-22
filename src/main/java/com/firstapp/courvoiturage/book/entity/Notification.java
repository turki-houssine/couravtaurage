package com.firstapp.courvoiturage.book.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Data
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "destinataire_id")
    private Utilisateur destinataire; // le passager qui reçoit la notification

    @ManyToOne
    @JoinColumn(name = "trajet_id")
    private Trajet trajet; // le trajet concerné

    @Enumerated(EnumType.STRING)
    private TypeNotification type;
    private Long reservationId;
    private String message;

    private boolean lu = false; // false par défaut, vrai une fois consultée

    private LocalDateTime dateCreation;

    public void setRsee(Long id) {
    }
}
