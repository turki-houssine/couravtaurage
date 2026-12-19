package com.firstapp.courvoiturage.book.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Data
public class Avis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private int note; // 1 à 5

    private String commentaire;

    // ⭐ Avis détaillé (facultatif, de 1 à 5)
    private Integer notePonctualite;
    private Integer noteConduite;
    private Integer noteProprete;

    private LocalDateTime dateAvis;

    @ManyToOne
    @JoinColumn(name = "auteur_id")
    private Utilisateur auteur; // celui qui note

    @ManyToOne
    @JoinColumn(name = "destinataire_id")
    private Utilisateur destinataire; // celui qui est noté

    @ManyToOne
    @JoinColumn(name = "trajet_id")
    private Trajet trajet;

    // optionnel — pour savoir dans quel contexte l'avis a été donné
}