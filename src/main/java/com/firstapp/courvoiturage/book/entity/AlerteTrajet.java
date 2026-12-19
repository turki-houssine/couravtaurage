package com.firstapp.courvoiturage.book.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** « Préviens-moi si quelqu'un propose Kélibia → Tunis (vendredi) » */
@Entity
@Table(name = "alerte_trajet")
@Data
public class AlerteTrajet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "utilisateur_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Utilisateur utilisateur;

    @Column(nullable = false, length = 120)
    private String villeDepart;

    @Column(nullable = false, length = 120)
    private String villeArrivee;

    // null = n'importe quel jour
    private LocalDate date;

    private LocalDateTime dateCreation;
}
