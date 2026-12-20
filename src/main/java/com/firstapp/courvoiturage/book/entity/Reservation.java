package com.firstapp.courvoiturage.book.entity;
import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;


@Entity
@Data

public class Reservation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private int nombrePlaces;
    @Enumerated(EnumType.STRING)
    private StatutReservation statut; // e.g., "CONFIRME", "ANNULE" [cite: 4]
    private LocalDateTime dateReservation;

    @ManyToOne
    @JoinColumn(name = "trajet_id")
    private Trajet trajet;

    @ManyToOne
    @JoinColumn(name = "passager_id")
    private Utilisateur passager;
    private boolean avisDemande = false;
    private boolean annulePourNonReponse;
    private BigDecimal prix;

    // 🔁 Abonnement : même identifiant pour toutes les dates réservées ensemble
    @jakarta.persistence.Column(length = 40)
    private String abonnementId;
}
