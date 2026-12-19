package com.firstapp.courvoiturage.book.DTO;

import com.firstapp.courvoiturage.book.entity.Blacklist;

import java.time.LocalDateTime;

public record BlacklistDto(
        Long id,
        Long utilisateurBloqueId,
        String nomUtilisateurBloque,
        String prenomUtilisateurBloque,
        LocalDateTime dateBlocage
) {
    public static BlacklistDto from(Blacklist b) {
        return new BlacklistDto(
                b.getId(),
                b.getUtilisateurBloque().getId(),
                b.getUtilisateurBloque().getNom(),
                b.getUtilisateurBloque().getPrenom(),
                b.getDateBlocage()
        );
    }
}