package com.firstapp.courvoiturage.book.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MessageCreateDto {

    @NotNull(message = "L'expéditeur est obligatoire")
    private Long expediteurId;

    @NotNull(message = "Le destinataire est obligatoire")
    private Long destinataireId;

    @NotBlank(message = "Le message ne peut pas être vide")
    private String contenu;

    // Facultatif : id du message auquel on répond
    private Long reponseAId;
}