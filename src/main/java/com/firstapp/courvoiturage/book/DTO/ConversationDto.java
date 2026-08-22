package com.firstapp.courvoiturage.book.DTO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ConversationDto {

    private Long utilisateurId;      // l'autre personne dans la conversation
    private String nom;
    private String prenom;
    private String photoUrl;

    private String dernierMessage;
    private LocalDateTime dateDernierMessage;
    private boolean dernierMessageDeMoi;

    private long nombreNonLus;
}