package com.firstapp.courvoiturage.book.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDate;

/** 🎉 Événement (match, festival, fin de semestre…) vers lequel des trajets sont proposés. */
@Entity
@Table(name = "evenement")
@Data
public class Evenement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nom;

    // Lieu : sert aussi de ville d'arrivée par défaut des trajets
    @Column(nullable = false, length = 120)
    private String ville;

    @Column(nullable = false)
    private LocalDate date;

    @Column(length = 8)
    private String emoji;
}
