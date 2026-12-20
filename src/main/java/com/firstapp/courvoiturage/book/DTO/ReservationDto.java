package com.firstapp.courvoiturage.book.DTO;

import com.firstapp.courvoiturage.book.entity.StatutReservation;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReservationDto {
    private Long id;
    private int nombrePlaces;
    private StatutReservation statut;
    private LocalDateTime dateReservation;
    private boolean annulePourNonReponse;

    // Infos du trajet (aplaties, pas d'objet imbriqué complexe)
    private Long trajetId;
    private String villeDepart;
    private String villeArrivee;
    private LocalDateTime dateDepart;
    private Long conducteurId;

    // Infos du conducteur (aplaties)
    private String conducteurNom;
    private String conducteurPrenom;

    // 👇 AJOUT
    private BigDecimal prix;
    // 👇 AJOUTÉ — infos de l'avis existant (null si pas encore d'avis)
    private Long avisId;
    private Integer avisNote;
    private String avisCommentaire;
    private Integer nombrePassagers;

    // 🔁 Abonnement (plusieurs dates d'un trajet régulier réservées ensemble)
    private String abonnementId;

    // 🎫 Billet (seulement dans la liste du passager)
    private String codeEmbarquement;
    private Boolean embarque;
    private Boolean absent;
}