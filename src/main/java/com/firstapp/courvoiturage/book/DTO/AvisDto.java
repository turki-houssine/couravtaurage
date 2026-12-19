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
public class AvisDto {
    private Long id;
    private int note;
    private String commentaire;

    private Integer notePonctualite;
    private Integer noteConduite;
    private Integer noteProprete;
    private LocalDateTime dateAvis;
    private Long auteurId;
    private String auteurNom;
    private String auteurPrenom;
    private Long destinataireId;
    private Long trajetId;
}