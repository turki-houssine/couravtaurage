package com.firstapp.courvoiturage.book.DTO;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AvisCreateDto {

    @NotNull(message = "L'auteur de l'avis est obligatoire")
    private Long auteurId;

    @NotNull(message = "Le destinataire de l'avis est obligatoire")
    private Long destinataireId;

    private Long trajetId; // optionnel

    @Min(value = 1, message = "La note minimale est 1")
    @Max(value = 5, message = "La note maximale est 5")
    private int note;

    private String commentaire;

    private Integer notePonctualite;
    private Integer noteConduite;
    private Integer noteProprete;
}