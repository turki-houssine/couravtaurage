package com.firstapp.courvoiturage.book.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

/** 🚩 Signalement d'un utilisateur ou d'un trajet, traité par un administrateur. */
@Entity
@Table(name = "signalement")
@Data
public class Signalement {

    public enum Motif { COMPORTEMENT, ARNAQUE, ABSENT, CONDUITE_DANGEREUSE, CONTENU_INAPPROPRIE, AUTRE }
    public enum Statut { EN_ATTENTE, TRAITE, REJETE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "auteur_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Utilisateur auteur;

    // Personne signalée (facultatif si c'est un trajet)
    @ManyToOne
    @JoinColumn(name = "utilisateur_signale_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Utilisateur utilisateurSignale;

    // Trajet signalé (facultatif)
    @ManyToOne
    @JoinColumn(name = "trajet_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Trajet trajet;

    @Enumerated(EnumType.STRING)
    @Column(length = 30, nullable = false)
    private Motif motif;

    @Column(length = 1000)
    private String details;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private Statut statut = Statut.EN_ATTENTE;

    @Column(length = 500)
    private String noteAdmin;

    private LocalDateTime dateCreation;
    private LocalDateTime dateTraitement;
}
