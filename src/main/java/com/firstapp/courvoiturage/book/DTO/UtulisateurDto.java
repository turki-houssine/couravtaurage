package com.firstapp.courvoiturage.book.DTO;

import com.firstapp.courvoiturage.book.entity.Genre;
import com.firstapp.courvoiturage.book.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class UtulisateurDto {

    private Long id;

    @NotBlank(message = "votre nom est obligatoire !!!")
    private String nom;

    @NotBlank(message = "votre prenom est obligatoire !!!")
    private String prenom;

    @Email(message = "votre esmail est invalide !!!")
    @NotBlank(message = "email est obligatoire!!!")
    private String email;

    private String telephone;

    private String photoUrl; // 👈 AJOUTÉ — nécessaire pour stocker le chemin de la photo de profil

    private LocalDate dateInscription;
    private LocalDate dateNaissance;

    private Genre genre;
    private String bio;
    private String adresse;
    private String ville;
    private boolean accepteMusique;
    private boolean accepteAnimaux;
    private boolean accepteFumeur;

    @NotBlank(message = "le mot de passe est obligatoire !!!")
    private String motDePasse;

    private Role role;
    private boolean estVerifie;
    private Double noteMoyenneConducteur;
    private Integer nombreAvisConducteur;
    private Integer nombreTrajets;
    private Integer nombrePassagers;

    // ↩️ Annulations (confiance) et 🎁 parrainage
    private Integer nombreAnnulations;
    private Integer nombreFilleuls;
    private Integer nombreAbsences;

    /** Code d'un parrain saisi à l'inscription (jamais renvoyé dans les réponses). */
    @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.WRITE_ONLY)
    private String codeParrain;
}