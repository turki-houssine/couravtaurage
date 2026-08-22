package com.firstapp.courvoiturage.book.DTO;

import lombok.Data;

@Data
public class VehiculeDto {

    private Long id;
    private String marque;
    private String modele;
    private String couleur;
    private String immatriculation;
    private int nombrePlaces;

    private Long proprietaireId;
    private String proprietaireNom;
    private String photoUrl;
    private Integer annee;
}
