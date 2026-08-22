package com.firstapp.courvoiturage.book.mapper;

import com.firstapp.courvoiturage.book.DTO.AvisDto;
import com.firstapp.courvoiturage.book.entity.Avis;
import org.springframework.stereotype.Component;

@Component
public class AvisMapper {

    public AvisDto toDto(Avis avis) {
        return AvisDto.builder()
                .id(avis.getId())
                .note(avis.getNote())
                .commentaire(avis.getCommentaire())
                .dateAvis(avis.getDateAvis())
                .auteurId(avis.getAuteur().getId())
                .auteurNom(avis.getAuteur().getNom())
                .auteurPrenom(avis.getAuteur().getPrenom())
                .destinataireId(avis.getDestinataire().getId())
                .trajetId(avis.getTrajet() != null ? avis.getTrajet().getId() : null)
                .build();
    }
}