package com.firstapp.courvoiturage.book.DTO;

import com.firstapp.courvoiturage.book.entity.StatutTrajet;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;



@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder

public class TrajetDto {
    private Long id;
    private String villeDepart;
    private Double latDepart;
    private Double lngDepart;
    private String villeArrivee;
    private Double latArrivee;
    private Double lngArrivee;
    private LocalDateTime dateDepart;
    private LocalDateTime dateArrivee;
    private BigDecimal prixParPlace;
    private int placesDisponibles;
    private StatutTrajet statut;
    private String description;
    private Long conducteurId;
    private Long vehiculeId;
    private String conducteurNom;


    private String conducteurPrenom;
    private String conducteurPhotoUrl;
    private Double noteMoyenneConducteur;
    private Integer nombreAvisConducteur;

    // 🤝 Confiance
    private Boolean femmesUniquement;
    private String serieId;
    private Boolean conducteurVerifie;
    private Integer conducteurNombreTrajets;
    private java.util.List<String> badgesConducteur;

    private String lieuRendezVous;
    private Double latRendezVous;
    private Double lngRendezVous;
    private java.math.BigDecimal peageParPassager;
    private Boolean etudiant;
    private String conducteurNiveau;

    private String bagage;
    private Boolean climatisation;
    private Boolean musique;
    private Boolean animaux;
    private java.util.List<String> arrets;
    private Long evenementId;

}