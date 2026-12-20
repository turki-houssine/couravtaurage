package com.firstapp.courvoiturage.book.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
@Entity
@Data
public class Trajet {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String villeDepart;
    private Double latDepart;   // 👈 AJOUTE
    private Double lngDepart;   // 👈 AJOUTE

    private String villeArrivee;
    private Double latArrivee;  // 👈 AJOUTE
    private Double lngArrivee;  // 👈 AJOUTE

    private LocalDateTime dateDepart;
    private LocalDateTime dateArrivee;
    private BigDecimal prixParPlace;
    private int placesDisponibles;
    @Enumerated(EnumType.STRING)
    private StatutTrajet statut;
    private String description;
    private boolean avisDemande = false;

    // 👩 Trajet réservé aux femmes (proposé par une conductrice)
    private Boolean femmesUniquement = false;

    // 🔁 Trajets réguliers : même identifiant pour tous les trajets d'une série
    @Column(length = 40)
    private String serieId;

    // 📍 Lieu de rendez-vous précis (« devant la station Agil ») + position sur la carte
    @Column(length = 200)
    private String lieuRendezVous;
    private Double latRendezVous;
    private Double lngRendezVous;

    // 🛣️ Péage par passager (DT), si le trajet passe par l'autoroute
    private java.math.BigDecimal peageParPassager;

    // 🎓 Trajet pour étudiants (vers une université / un ISET)
    private Boolean etudiant = false;

    // 🧳 Bagages (PETIT, MOYEN, GRAND) et confort
    @Column(length = 10)
    private String bagage;
    private Boolean climatisation;
    private Boolean musique;
    private Boolean animaux;

    // 📍 Arrêts intermédiaires, dans l'ordre, séparés par « | » (ex. « Korba|Nabeul »)
    @Column(length = 500)
    private String arrets;

    // 🎉 Événement desservi (match, festival…)
    private Long evenementId;

    @ManyToOne
    @JoinColumn(name = "conducteur_id")
    private Utilisateur conducteur;

    @ManyToOne
    @JoinColumn(name = "vehicule_id")
    private Vehicule vehicule;

    @OneToMany(mappedBy = "trajet", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    private List<Reservation> reservations;

    @OneToMany(mappedBy = "trajet", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    private List<Avis> avis;
}