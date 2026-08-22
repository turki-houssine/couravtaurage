package com.firstapp.courvoiturage.book.DTO;

import lombok.Data;

@Data
public class Confirmactionrequestdto {
    private String email;
    private Long conversationId;
    private String actionId;
    private boolean confirmer; // true = exécuter, false = annuler
}