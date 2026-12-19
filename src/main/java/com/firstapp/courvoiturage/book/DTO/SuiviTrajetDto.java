package com.firstapp.courvoiturage.book.DTO;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** État du suivi en direct d'un trajet (carte du passager ou lien de partage). */
@Data
@NoArgsConstructor
public class SuiviTrajetDto {
    private Long trajetId;
    private boolean actif;          // le conducteur partage sa position
    private boolean arriveAuRdv;    // « Je suis arrivé au point de rendez-vous »
    private LocalDateTime demarreA;
    private PositionDto position;   // dernière position connue (null si pas encore reçue)

    private String villeDepart;
    private Double latDepart;
    private Double lngDepart;
    private String villeArrivee;
    private Double latArrivee;
    private Double lngArrivee;
    private LocalDateTime dateDepart;

    private Long conducteurId;
    private String conducteurPrenom;
    private String conducteurNom;
    private String conducteurPhotoUrl;

    private String vehicule;        // ex. « Peugeot 208 · grise »
    private String immatriculation;
}
