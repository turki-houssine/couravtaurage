package com.firstapp.courvoiturage.book.DTO;



import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DemandeAmiRequest {

    @NotNull(message = "L'identifiant de l'expéditeur est obligatoire")
    private Long expediteurId;

    @NotNull(message = "L'identifiant du destinataire est obligatoire")
    private Long destinataireId;
}