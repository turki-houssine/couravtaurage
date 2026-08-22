package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.DTO.UserDataExportDto;
import com.firstapp.courvoiturage.book.entity.*;
import com.firstapp.courvoiturage.book.mapper.Utulisateurmapper;
import com.firstapp.courvoiturage.book.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class UserDataService {

    private final UtilisateurRepository utilisateurRepository;
    private final TrajetRepository trajetRepository;
    private final ReservationRepository reservationRepository;
    private final MessageRepository messageRepository;
    private final AvisRepository avisRepository;
    private final PaiementRepository paiementRepository;
    private final VehiculeRepository vehiculeRepository;
    private final Utulisateurmapper utulisateurmapper;

    public UserDataExportDto getAllUserData(String email) {
        Utilisateur user = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable"));

        UserDataExportDto dto = new UserDataExportDto();

        // Profil — passe par le mapper dédié (jamais le mot de passe dans l'export)
        dto.setProfil(utulisateurmapper.toProfilExportDto(user));

        dto.setVehicules(vehiculeRepository.findByProprietaireId(user.getId()).stream()
                .map(this::toVehiculeDto).toList());

        dto.setTrajetsProposes(trajetRepository.findByConducteurId(user.getId()).stream()
                .map(this::toTrajetDto).toList());

        dto.setReservations(reservationRepository.findByPassagerId(user.getId()).stream()
                .map(this::toReservationDto).toList());

        dto.setMessagesEnvoyes(messageRepository.findByExpediteurId(user.getId()).stream()
                .map(m -> toMessageDto(m, m.getDestinataire())).toList());

        dto.setMessagesRecus(messageRepository.findByDestinataireId(user.getId()).stream()
                .map(m -> toMessageDto(m, m.getExpediteur())).toList());

        dto.setAvisDonnes(avisRepository.findByAuteurId(user.getId()).stream()
                .map(a -> toAvisDto(a, a.getDestinataire())).toList());

        dto.setAvisRecus(avisRepository.findByDestinataireId(user.getId()).stream()
                .map(a -> toAvisDto(a, a.getAuteur())).toList());

        dto.setPaiements(paiementRepository.findByUtilisateurId(user.getId()).stream()
                .map(this::toPaiementDto).toList());

        return dto;
    }

    @Transactional
    public void desactiverCompte(String email) {
        Utilisateur user = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable"));
        user.setCompteDesactive(true);
        user.setDateDesactivation(LocalDateTime.now());
        utilisateurRepository.save(user);
    }

    // ---------------- mapping (autres entités) ----------------

    private UserDataExportDto.VehiculeDto toVehiculeDto(Vehicule v) {
        var dto = new UserDataExportDto.VehiculeDto();
        dto.setId(v.getId());
        dto.setMarque(v.getMarque());
        dto.setModele(v.getModele());
        dto.setCouleur(v.getCouleur());
        dto.setImmatriculation(v.getImmatriculation());
        dto.setNombrePlaces(v.getNombrePlaces());
        dto.setAnnee(v.getAnnee());
        return dto;
    }

    private UserDataExportDto.TrajetDto toTrajetDto(Trajet t) {
        var dto = new UserDataExportDto.TrajetDto();
        dto.setId(t.getId());
        // ⚠️ à compléter — envoie-moi Trajet.java pour que je remplisse
        // villeDepart / villeArrivee / dateDepart / prix avec les vrais noms de champs
        return dto;
    }

    private UserDataExportDto.ReservationDto toReservationDto(Reservation r) {
        var dto = new UserDataExportDto.ReservationDto();
        dto.setId(r.getId());
        dto.setNombrePlaces(r.getNombrePlaces());
        dto.setStatut(r.getStatut() != null ? r.getStatut().name() : null);
        dto.setDateReservation(r.getDateReservation());
        dto.setPrix(r.getPrix());
        dto.setTrajetId(r.getTrajet() != null ? r.getTrajet().getId() : null);
        return dto;
    }

    private UserDataExportDto.MessageDto toMessageDto(Message m, Utilisateur correspondant) {
        var dto = new UserDataExportDto.MessageDto();
        dto.setId(m.getId());
        dto.setContenu(m.getContenu());
        dto.setDateEnvoi(m.getDateEnvoi());
        dto.setTypeMessage(m.getTypeMessage() != null ? m.getTypeMessage().name() : null);
        dto.setCorrespondantEmail(correspondant != null ? correspondant.getEmail() : null);
        return dto;
    }

    private UserDataExportDto.AvisDto toAvisDto(Avis a, Utilisateur autrePersonne) {
        var dto = new UserDataExportDto.AvisDto();
        dto.setId(a.getId());
        dto.setNote(a.getNote());
        dto.setCommentaire(a.getCommentaire());
        dto.setDateAvis(a.getDateAvis());
        dto.setAutrePersonneEmail(autrePersonne != null ? autrePersonne.getEmail() : null);
        dto.setTrajetId(a.getTrajet() != null ? a.getTrajet().getId() : null);
        return dto;
    }

    private UserDataExportDto.PaiementDto toPaiementDto(Paiement p) {
        var dto = new UserDataExportDto.PaiementDto();
        dto.setId(p.getId());
        dto.setMontant(p.getMontant());
        dto.setStatut(p.getStatut() != null ? p.getStatut().name() : null);
        dto.setMethode(p.getMethode() != null ? p.getMethode().name() : null);
        dto.setReferenceTransaction(p.getReferenceTransaction());
        dto.setDatePaiement(p.getDatePaiement());
        dto.setTrajetId(p.getTrajet() != null ? p.getTrajet().getId() : null);
        return dto;
    }
}