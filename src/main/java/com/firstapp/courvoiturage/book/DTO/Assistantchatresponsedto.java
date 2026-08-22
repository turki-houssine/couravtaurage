package com.firstapp.courvoiturage.book.DTO;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Assistantchatresponsedto {

    private Long conversationId;

    // Texte à afficher dans la bulle de chat
    private String reponse;

    // "MESSAGE", "CONFIRMATION_REQUIRED" ou "FORMULAIRE_REQUIS"
    private String type;

    // Rempli uniquement si type == CONFIRMATION_REQUIRED
    private String actionId;

    // Résumé lisible de l'action proposée (ex: {"action":"reserver_place","trajet":"Tunis→Sousse","places":2})
    private Map<String, Object> actionApercu;

    // Rempli uniquement si type == FORMULAIRE_REQUIS : "TRAJET" ou "VEHICULE"
    private String formulaire;

    // Rempli uniquement si type == FORMULAIRE_REQUIS : valeurs déjà connues pour pré-remplir le formulaire
    private Map<String, Object> donneesFormulaire;
}