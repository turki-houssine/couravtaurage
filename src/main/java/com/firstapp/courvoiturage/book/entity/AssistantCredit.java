package com.firstapp.courvoiturage.book.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Solde de messages bonus d'un utilisateur. Les messages achetés n'expirent pas à minuit :
 * ils sont consommés un par un, seulement quand les 30 messages gratuits du jour sont épuisés.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "assistant_credits",
        uniqueConstraints = @UniqueConstraint(name = "uk_credit_utilisateur", columnNames = "utilisateurId"))
public class AssistantCredit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long utilisateurId;

    @Column(nullable = false)
    private int solde;

    public AssistantCredit(Long utilisateurId, int solde) {
        this.utilisateurId = utilisateurId;
        this.solde = solde;
    }
}