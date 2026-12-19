package com.firstapp.courvoiturage.book.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Un appel vocal ou vidéo entre deux amis.
 * Le son et l'image passent par Agora ; cette table sert seulement à la "sonnerie"
 * (qui appelle qui, décroché / refusé / terminé) et à l'historique.
 */
@Entity
@Table(name = "appel")
@Data
public class Appel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "appelant_id", nullable = false)
    private Utilisateur appelant;

    @ManyToOne
    @JoinColumn(name = "destinataire_id", nullable = false)
    private Utilisateur destinataire;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeAppel type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutAppel statut;

    // Nom du canal Agora (unique pour chaque appel)
    @Column(nullable = false, length = 64)
    private String canal;

    private LocalDateTime dateCreation;
    private LocalDateTime dateReponse;
    private LocalDateTime dateFin;
}
