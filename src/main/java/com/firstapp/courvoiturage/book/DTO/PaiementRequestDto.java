package com.firstapp.courvoiturage.book.DTO;

import com.firstapp.courvoiturage.book.entity.MethodePaiement;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PaiementRequestDto {

    @NotNull(message = "l'utilisateur est obligatoire !!!")
    private Long utilisateurId;

    // optionnel : si le paiement concerne un trajet reserve
    private Long trajetId;

    @NotNull(message = "le montant est obligatoire !!!")
    @DecimalMin(value = "0.01", message = "le montant doit etre superieur a 0")
    private Double montant;

    @NotNull(message = "la methode de paiement est obligatoire !!!")
    private MethodePaiement methode;
}