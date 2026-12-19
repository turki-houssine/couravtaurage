package com.firstapp.courvoiturage.book.DTO;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AvisUpdateDto {

    @NotNull
    @Min(1)
    @Max(5)
    private Integer note;

    @NotBlank
    private String commentaire;

    private Integer notePonctualite;
    private Integer noteConduite;
    private Integer noteProprete;
}