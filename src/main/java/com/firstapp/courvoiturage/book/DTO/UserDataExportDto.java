package com.firstapp.courvoiturage.book.DTO;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class UserDataExportDto {
    private ProfilDto profil;
    private List<VehiculeDto> vehicules;
    private List<TrajetDto> trajetsProposes;
    private List<ReservationDto> reservations;
    private List<MessageDto> messagesEnvoyes;
    private List<MessageDto> messagesRecus;
    private List<AvisDto> avisDonnes;
    private List<AvisDto> avisRecus;
    private List<PaiementDto> paiements;

    @Data
    public static class ProfilDto {
        private Long id;
        private String nom;
        private String prenom;
        private String email;
        private String telephone;
        private String photoUrl;
        private LocalDate dateInscription;
        private LocalDate dateNaissance;
        private String genre;
        private String bio;
        private String adresse;
        private String ville;
        private boolean accepteMusique;
        private boolean accepteAnimaux;
        private boolean accepteFumeur;
        private Double noteMoyenneConducteur;
        private Integer nombreAvisConducteur;
        private Double noteMoyennePassager;
        private Integer nombreAvisPassager;
        private int nombreTrajets;
    }

    @Data
    public static class VehiculeDto {
        private Long id;
        private String marque;
        private String modele;
        private String couleur;
        private String immatriculation;
        private int nombrePlaces;
        private Integer annee;
    }

    @Data
    public static class TrajetDto {
        private Long id;
        // ⚠️ adapte ces champs à ta vraie entité Trajet
        private String villeDepart;
        private String villeArrivee;
        private LocalDateTime dateDepart;
        private BigDecimal prix;
    }

    @Data
    public static class ReservationDto {
        private Long id;
        private int nombrePlaces;
        private String statut;
        private LocalDateTime dateReservation;
        private BigDecimal prix;
        private Long trajetId;
    }

    @Data
    public static class MessageDto {
        private Long id;
        private String contenu;
        private LocalDateTime dateEnvoi;
        private String typeMessage;
        private String correspondantEmail; // l'autre personne de la conversation
    }

    @Data
    public static class AvisDto {
        private Long id;
        private int note;
        private String commentaire;
        private LocalDateTime dateAvis;
        private String autrePersonneEmail;
        private Long trajetId;
    }

    @Data
    public static class PaiementDto {
        private Long id;
        private Double montant;
        private String statut;
        private String methode;
        private String referenceTransaction;
        private LocalDateTime datePaiement;
        private Long trajetId;
    }
}