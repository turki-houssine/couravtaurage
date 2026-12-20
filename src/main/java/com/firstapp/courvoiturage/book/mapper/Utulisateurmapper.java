package com.firstapp.courvoiturage.book.mapper;

import com.firstapp.courvoiturage.book.DTO.UserDataExportDto;
import com.firstapp.courvoiturage.book.DTO.UtulisateurDto;
import com.firstapp.courvoiturage.book.entity.Utilisateur;
import org.springframework.stereotype.Component;

@Component
public class Utulisateurmapper {

    // Entité -> DTO (version simple, sans stats calculées)
    public UtulisateurDto toDto(Utilisateur u) {
        return toDto(u, null);
    }

    // surcharge qui accepte le nombre de passagers calculé par le service
    public UtulisateurDto toDto(Utilisateur u, Integer nombrePassagers) {
        if (u == null) return null;

        return UtulisateurDto.builder()
                .id(u.getId())
                .nom(u.getNom())
                .prenom(u.getPrenom())
                .email(u.getEmail())
                .motDePasse(u.getMotDePasse())
                .telephone(u.getTelephone())
                .photoUrl(u.getPhotoUrl())
                .dateInscription(u.getDateInscription())
                .dateNaissance(u.getDateNaissance())
                .genre(u.getGenre())
                .bio(u.getBio())
                .adresse(u.getAdresse())
                .ville(u.getVille())
                .accepteMusique(u.isAccepteMusique())
                .accepteAnimaux(u.isAccepteAnimaux())
                .accepteFumeur(u.isAccepteFumeur())
                .role(u.getRole())
                .estVerifie(u.isEstVerifie())
                .noteMoyenneConducteur(u.getNoteMoyenneConducteur())
                .nombreAvisConducteur(u.getNombreAvisConducteur())
                .nombreTrajets(u.getNombreTrajets())
                .nombrePassagers(nombrePassagers)
                .nombreAnnulations(u.getNombreAnnulations() == null ? 0 : u.getNombreAnnulations())
                .nombreFilleuls(u.getNombreFilleuls() == null ? 0 : u.getNombreFilleuls())
                .nombreAbsences(u.getNombreAbsences() == null ? 0 : u.getNombreAbsences())
                .build();
    }

    // DTO -> Entité (inchangé)
    public Utilisateur toUtulisateur(UtulisateurDto dto) {
        if (dto == null) return null;

        return Utilisateur.builder()
                .id(dto.getId())
                .nom(dto.getNom())
                .prenom(dto.getPrenom())
                .email(dto.getEmail())
                .motDePasse(dto.getMotDePasse())
                .telephone(dto.getTelephone())
                .photoUrl(dto.getPhotoUrl())
                .dateInscription(dto.getDateInscription())
                .dateNaissance(dto.getDateNaissance())
                .genre(dto.getGenre())
                .bio(dto.getBio())
                .adresse(dto.getAdresse())
                .ville(dto.getVille())
                .accepteMusique(dto.isAccepteMusique())
                .accepteAnimaux(dto.isAccepteAnimaux())
                .accepteFumeur(dto.isAccepteFumeur())
                .role(dto.getRole())
                .build();
    }

    // 👇 AJOUTÉ — mapping spécifique pour l'export RGPD (jamais de mot de passe)
    public UserDataExportDto.ProfilDto toProfilExportDto(Utilisateur u) {
        if (u == null) return null;

        var dto = new UserDataExportDto.ProfilDto();
        dto.setId(u.getId());
        dto.setNom(u.getNom());
        dto.setPrenom(u.getPrenom());
        dto.setEmail(u.getEmail());
        dto.setTelephone(u.getTelephone());
        dto.setPhotoUrl(u.getPhotoUrl());
        dto.setDateInscription(u.getDateInscription());
        dto.setDateNaissance(u.getDateNaissance());
        dto.setGenre(u.getGenre() != null ? u.getGenre().name() : null);
        dto.setBio(u.getBio());
        dto.setAdresse(u.getAdresse());
        dto.setVille(u.getVille());
        dto.setAccepteMusique(u.isAccepteMusique());
        dto.setAccepteAnimaux(u.isAccepteAnimaux());
        dto.setAccepteFumeur(u.isAccepteFumeur());
        dto.setNoteMoyenneConducteur(u.getNoteMoyenneConducteur());
        dto.setNombreAvisConducteur(u.getNombreAvisConducteur());
        dto.setNoteMoyennePassager(u.getNoteMoyennePassager());
        dto.setNombreAvisPassager(u.getNombreAvisPassager());
        dto.setNombreTrajets(u.getNombreTrajets());
        return dto;
    }
}