package com.firstapp.courvoiturage.book.DTO;

import com.firstapp.courvoiturage.book.entity.StatutTrajet;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
@Data
public class TrajetCreateDto {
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

    // 👩 Réservé aux femmes
    private Boolean femmesUniquement;

    // 🔁 Trajet régulier : jours de la semaine (1 = lundi … 7 = dimanche) et nombre de semaines
    private java.util.List<Integer> repetitionJours;
    private Integer repetitionSemaines;

    // 📍 Rendez-vous, 🛣️ péage, 🎓 étudiants
    private String lieuRendezVous;
    private Double latRendezVous;
    private Double lngRendezVous;
    private java.math.BigDecimal peageParPassager;
    private Boolean etudiant;

    // 🧳 confort, 📍 arrêts, 🎉 événement
    private String bagage;
    private Boolean climatisation;
    private Boolean musique;
    private Boolean animaux;
    private java.util.List<String> arrets;
    private Long evenementId;
    
}