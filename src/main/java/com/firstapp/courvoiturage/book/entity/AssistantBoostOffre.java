package com.firstapp.courvoiturage.book.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Une offre = une réduction aléatoire valable pendant une fenêtre fixe (5 h par défaut),
 * identique pour tous les utilisateurs. "slot" = numéro de la fenêtre (epoch / durée) :
 * la contrainte d'unicité garantit qu'il n'y a jamais deux offres pour la même fenêtre,
 * même si deux requêtes arrivent en même temps.
 */
@Entity
@Getter
@Setter
@Table(name = "assistant_boost_offres",
        uniqueConstraints = @UniqueConstraint(name = "uk_boost_offre_slot", columnNames = "slot"))
public class AssistantBoostOffre {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long slot;

    @Column(nullable = false)
    private int pourcentageReduction;

    @Column(nullable = false)
    private LocalDateTime debut;

    @Column(nullable = false)
    private LocalDateTime fin;
}