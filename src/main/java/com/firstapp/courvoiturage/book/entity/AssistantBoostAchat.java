package com.firstapp.courvoiturage.book.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Historique des achats de packs de messages (un achat = 1 à N packs de +10 messages). */
@Entity
@Getter
@Setter
@Table(name = "assistant_boost_achats")
public class AssistantBoostAchat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long utilisateurId;

    private Long offreId;

    private int nombrePacks;

    /** Messages crédités une fois le paiement confirmé (nombrePacks x messages par pack). */
    private int messagesCredites;

    /** Prix total AVANT réduction. */
    @Column(precision = 10, scale = 2)
    private BigDecimal prixBase;

    private int pourcentageReduction;

    /** Prix total réellement payé (prix figé côté serveur au moment de l'achat). */
    @Column(precision = 10, scale = 2)
    private BigDecimal prixPaye;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Statut statut = Statut.EN_ATTENTE;

    /** Référence renvoyée par le prestataire de paiement (Konnect, etc.). */
    private String referencePaiement;

    private LocalDateTime dateAchat;

    @PrePersist
    public void prePersist() {
        if (dateAchat == null) {
            dateAchat = LocalDateTime.now();
        }
    }

    public enum Statut {
        EN_ATTENTE, PAYE, ECHOUE
    }
}