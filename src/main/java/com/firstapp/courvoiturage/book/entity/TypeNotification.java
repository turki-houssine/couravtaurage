package com.firstapp.courvoiturage.book.entity;

public enum TypeNotification {
    TRAJET_MODIFIE,
    TRAJET_ANNULE,
    RESERVATION_CONFIRMEE,
    TRAJET_AUJOURD_HUI,
    RESERVATION_DEMANDE,
    DEMANDE_AVIS,
    AVIS_A_DONNER,
    NOUVEL_AVIS_RECU,
    COMPTE_VERIFIE,
    NOUVEAU_MESSAGE, // 👈 nouveau
    ALERTE_TRAJET,   // « Préviens-moi si quelqu'un propose ce trajet »
    RAPPEL_DEPART,   // ⏰ 1 h avant le départ
    RESERVATION_ANNULEE, // la place a été libérée
    SIGNALEMENT,     // pour l'administrateur
    PARRAINAGE       // un ami s'est inscrit avec votre lien

    // tu pourras en ajouter d'autres plus tard (DEMANDE_AMI_RECUE, etc.)
}