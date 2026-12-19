package com.firstapp.courvoiturage.book.DTO;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AvisTrajetDto {
    private Long id;
    private Long auteurId;
    private String auteurNom;
    private String auteurPrenom;
    private String auteurPhotoUrl;
    private int note;
    private String commentaire;
    private LocalDateTime dateAvis;
}