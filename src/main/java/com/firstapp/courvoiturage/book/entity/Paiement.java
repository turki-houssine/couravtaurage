package com.firstapp.courvoiturage.book.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Builder
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Paiement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Double montant;

    @Enumerated(EnumType.STRING)
    private StatutPaiement statut;

    @Enumerated(EnumType.STRING)
    private MethodePaiement methode;

    // reference generee (ex: transaction locale ou id externe si un jour un prestataire est branche)
    private String referenceTransaction;

    private LocalDateTime datePaiement;

    @ManyToOne
    @JoinColumn(name = "utilisateur_id", nullable = false)
    @JsonIgnore
    private Utilisateur utilisateur;

    @ManyToOne
    @JoinColumn(name = "trajet_id")
    @JsonIgnore
    private Trajet trajet;

    @PrePersist
    public void prePersist() {
        if (this.datePaiement == null) {
            this.datePaiement = LocalDateTime.now();
        }
        if (this.statut == null) {
            this.statut = StatutPaiement.EN_ATTENTE;
        }
        if (this.referenceTransaction == null) {
            this.referenceTransaction = "PMT-" + System.currentTimeMillis();
        }
    }
}