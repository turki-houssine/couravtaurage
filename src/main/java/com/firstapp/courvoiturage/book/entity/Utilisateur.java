package com.firstapp.courvoiturage.book.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
@Builder
@Entity
@Getter
@Setter
@NoArgsConstructor   // 👈 OBLIGATOIRE pour Hibernate, vérifie qu'elle est présente
@AllArgsConstructor
public class Utilisateur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nom;
    private String prenom;

    @Column(unique = true)
    private String email;

    @JsonIgnore
    private String motDePasse;

    private String telephone;

    // 📱 Numéro confirmé par SMS (si l'utilisateur change de numéro, il n'est plus vérifié)
    private String telephoneVerifie;

    private String photoUrl;
    private LocalDate dateInscription;
    private LocalDate dateNaissance;
    private boolean estVerifie;

    // 👇 AJOUTE — Genre
    @Enumerated(EnumType.STRING)
    private Genre genre;

    // 👇 AJOUTE — Bio
    @Column(columnDefinition = "TEXT")
    private String bio;

    // 👇 AJOUTE — Adresse / Ville
    private String adresse;
    private String ville;

    // 👇 AJOUTE — Préférences de trajet (en tant que conducteur)
    private boolean accepteMusique = true;
    private boolean accepteAnimaux = false;
    private boolean accepteFumeur = false;

    @OneToMany(mappedBy = "proprietaire", cascade = CascadeType.ALL, orphanRemoval = true) // 👈 Ajout ici
    @JsonIgnore
    private List<Vehicule> vehicules = new ArrayList<>();

    @OneToMany(mappedBy = "conducteur", cascade = CascadeType.ALL, orphanRemoval = true) // 👈 Ajout ici
    @JsonIgnore
    private List<Trajet> trajetsProposes = new ArrayList<>();

    @ManyToMany
    @JoinTable(
            name = "amitie",
            joinColumns = @JoinColumn(name = "utilisateur_id"),
            inverseJoinColumns = @JoinColumn(name = "ami_id")
    )
    @JsonIgnore
    private List<Utilisateur> amis = new ArrayList<>();


    // 👇 AJOUTE dans Utilisateur.java
    private Double noteMoyenne = 0.0;
    private int nombreAvis = 0; // utile pour le calcul incrémental
    private int nombreTrajets = 0; //

    // ↩️ Réservations confirmées annulées par cet utilisateur (affiché sur le profil, pour la confiance)
    private Integer nombreAnnulations = 0;

    // 🎫 Absences au rendez-vous (marquées par les conducteurs)
    private Integer nombreAbsences = 0;

    // 🎁 Parrainage : code personnel et parrain éventuel
    @Column(unique = true, length = 12)
    private String codeParrainage;
    private Long parrainId;
    private Integer nombreFilleuls = 0;
    @Enumerated(EnumType.STRING)
    private Role role = Role.USER;
    private String tokenVerification;
    private String resetPasswordToken;
    private LocalDateTime resetPasswordExpiration;
    @JsonIgnore
    @OneToMany(mappedBy = "destinataire")
    private List<Avis> avis; // 👈 USER par défaut
    private Double noteMoyenneConducteur = 0.0;
    private Integer nombreAvisConducteur = 0;

    private Double noteMoyennePassager = 0.0;
    private Integer nombreAvisPassager = 0;
    private LocalDateTime tokenVerificationExpiration;
    private boolean compteDesactive = false;
    private LocalDateTime dateDesactivation;
    @PrePersist
    public void prePersist() {
        if (this.dateInscription == null) {
            this.dateInscription = LocalDate.now();
        }
        this.estVerifie = false;
        this.compteDesactive= true;
    }

}