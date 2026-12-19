package com.firstapp.courvoiturage.book.entity;

public enum StatutAppel {
    SONNE,     // l'appelant attend, le destinataire voit l'appel entrant
    EN_COURS,  // le destinataire a décroché
    TERMINE,   // appel décroché puis raccroché
    REFUSE,    // le destinataire a refusé
    MANQUE     // personne n'a décroché (ou l'appelant a raccroché avant)
}
