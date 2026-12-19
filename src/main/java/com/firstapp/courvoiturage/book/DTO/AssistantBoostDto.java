package com.firstapp.courvoiturage.book.DTO;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class AssistantBoostDto {

    private AssistantBoostDto() {}

    /** Offre en cours : c'est elle qui alimente le compteur du haut de la page. */
    public record Offre(Long id,
                        int pourcentageReduction,
                        BigDecimal prixPackBase,
                        BigDecimal prixPackReduit,
                        BigDecimal prixParMessageBase,
                        BigDecimal prixParMessageReduit,
                        LocalDateTime debut,
                        LocalDateTime fin,
                        long secondesRestantes) {}

    /** restants = messages gratuits restants aujourd'hui + bonus. */
    public record Quota(int limiteParJour,
                        long utilises,
                        int bonusRestant,
                        int restants,
                        long secondesAvantReset) {}

    public record Infos(Offre offre,
                        int messagesParPack,
                        int maxPacksParAchat,
                        Quota quota) {}

    /** offreId = l'offre que l'utilisateur voit à l'écran (sert à détecter un changement de prix). */
    public record AchatRequest(Long offreId, Integer nombrePacks) {}

    public record AchatReponse(Long achatId,
                               String statut,
                               int messagesCredites,
                               BigDecimal prixPaye,
                               int pourcentageReduction,
                               int bonusRestant,
                               String urlPaiement) {}
}