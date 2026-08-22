package com.firstapp.courvoiturage.book.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;
@Data
@Entity
public class DemandeAmi {
    @Id
    @GeneratedValue
    private Long id;

    @ManyToOne
    private Utilisateur expediteur; // celui qui envoie la demande

    @ManyToOne
    private Utilisateur destinataire; // le conducteur

    @Enumerated(EnumType.STRING)
    private StatutDemande statut; // EN_ATTENTE, ACCEPTEE, REFUSEE

    private LocalDateTime dateEnvoi;
}

