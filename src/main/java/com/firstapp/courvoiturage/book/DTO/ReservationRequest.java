package com.firstapp.courvoiturage.book.DTO;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReservationRequest {

    @NotNull(message = "L'identifiant du passager est obligatoire")
    private Long passagerId;

    @NotNull(message = "L'identifiant du trajet est obligatoire")
    private Long trajetId;

    @Min(value = 1, message = "Vous devez réserver au moins 1 place")
    private int nombrePlaces;

    // 👇 AJOUT — optionnels : si absents, on facture le trajet complet
    private Double latDepart;
    private Double lngDepart;
    private Double latArrivee;
    private Double lngArrivee;
    private String lieuDepartTexte;
    private String lieuArriveeTexte;
}