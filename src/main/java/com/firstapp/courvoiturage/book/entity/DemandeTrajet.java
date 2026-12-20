package com.firstapp.courvoiturage.book.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 🙋 « Je cherche un trajet » : demande publiée par un passager, visible par les conducteurs. */
@Entity
@Table(name = "demande_trajet")
@Data
public class DemandeTrajet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "passager_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Utilisateur passager;

    @Column(nullable = false, length = 120)
    private String villeDepart;

    @Column(nullable = false, length = 120)
    private String villeArrivee;

    @Column(nullable = false)
    private LocalDate date;

    // « matin », « 8h-10h »… (facultatif)
    @Column(length = 40)
    private String moment;

    private Integer nombrePlaces = 1;

    @Column(length = 300)
    private String message;

    // true dès qu'un conducteur a publié un trajet correspondant
    private Boolean pourvue = false;

    private LocalDateTime dateCreation;
}
