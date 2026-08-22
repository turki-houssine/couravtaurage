package com.firstapp.courvoiturage.book.mapper;

import com.firstapp.courvoiturage.book.DTO.VehiculeDto;
import com.firstapp.courvoiturage.book.entity.Vehicule;
import org.springframework.stereotype.Component;

@Component
public class VehiculeMapper {

    public static VehiculeDto toDto(Vehicule vehicule) {

        if (vehicule == null) {
            return null;
        }

        VehiculeDto dto = new VehiculeDto();

        dto.setId(vehicule.getId());
        dto.setMarque(vehicule.getMarque());
        dto.setModele(vehicule.getModele());
        dto.setCouleur(vehicule.getCouleur());
        dto.setImmatriculation(vehicule.getImmatriculation());
        dto.setNombrePlaces(vehicule.getNombrePlaces());
        dto.setPhotoUrl(vehicule.getPhotoUrl());   // 👈 AJOUTE CETTE LIGNE

        if (vehicule.getProprietaire() != null) {
            dto.setProprietaireId(vehicule.getProprietaire().getId());
            dto.setProprietaireNom(vehicule.getProprietaire().getNom());
        }

        return dto;
    }

    public static Vehicule toEntity(VehiculeDto dto) {
        if (dto == null) {
            return null;
        }

        Vehicule vehicule = new Vehicule();

        vehicule.setId(dto.getId());
        vehicule.setMarque(dto.getMarque());
        vehicule.setModele(dto.getModele());
        vehicule.setCouleur(dto.getCouleur());
        vehicule.setImmatriculation(dto.getImmatriculation());
        vehicule.setNombrePlaces(dto.getNombrePlaces());
        vehicule.setPhotoUrl(dto.getPhotoUrl());   // 👈 optionnel mais cohérent

        return vehicule;
    }
}