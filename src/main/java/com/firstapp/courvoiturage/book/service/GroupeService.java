package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.DTO.GroupeDto;
import com.firstapp.courvoiturage.book.DTO.MembreDto;
import com.firstapp.courvoiturage.book.entity.Groupe;
import com.firstapp.courvoiturage.book.entity.Trajet;
import com.firstapp.courvoiturage.book.entity.Utilisateur;
import com.firstapp.courvoiturage.book.repository.GroupeRepository;
import com.firstapp.courvoiturage.book.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class GroupeService {

    private final GroupeRepository groupeRepository;
    private final UtilisateurRepository utilisateurRepository;

    // Appelé automatiquement à la création d'un trajet
    @Transactional
    public Groupe creerGroupePourTrajet(Trajet trajet) {
        if (trajet.getConducteur() == null) {
            return null; // pas de conducteur => pas de groupe
        }

        Groupe groupe = new Groupe();
        groupe.setNom(trajet.getVilleDepart() + " → " + trajet.getVilleArrivee());
        groupe.setTrajet(trajet);
        groupe.setAdmin(trajet.getConducteur());
        groupe.getMembres().add(trajet.getConducteur()); // l'admin est membre aussi

        return groupeRepository.save(groupe);
    }

    // Appelé automatiquement quand une réservation est confirmée
    @Transactional
    public void ajouterMembre(Long trajetId, Long utilisateurId) {
        Groupe groupe = groupeRepository.findByTrajetId(trajetId)
                .orElseThrow(() -> new RuntimeException("Aucun groupe trouvé pour ce trajet."));

        Utilisateur user = utilisateurRepository.findById(utilisateurId)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));

        if (!groupe.getMembres().contains(user)) {
            groupe.getMembres().add(user);
            groupeRepository.save(groupe);
        }
    }

    // Action manuelle de l'admin
    @Transactional
    public void supprimerMembre(Long groupeId, Long adminId, Long utilisateurId) {
        Groupe groupe = groupeRepository.findById(groupeId)
                .orElseThrow(() -> new RuntimeException("Groupe introuvable."));

        if (!groupe.getAdmin().getId().equals(adminId)) {
            throw new RuntimeException("Seul l'admin du groupe peut supprimer un membre.");
        }
        if (groupe.getAdmin().getId().equals(utilisateurId)) {
            throw new RuntimeException("L'admin ne peut pas être supprimé de son propre groupe.");
        }

        boolean removed = groupe.getMembres().removeIf(m -> m.getId().equals(utilisateurId));
        if (!removed) {
            throw new RuntimeException("Cet utilisateur ne fait pas partie du groupe.");
        }

        groupeRepository.save(groupe);
    }

    public GroupeDto getGroupeByTrajetId(Long trajetId) {
        Groupe groupe = groupeRepository.findByTrajetId(trajetId)
                .orElseThrow(() -> new RuntimeException("Aucun groupe trouvé pour ce trajet."));
        return toDto(groupe);
    }

    public GroupeDto toDto(Groupe g) {
        GroupeDto dto = new GroupeDto();
        dto.setId(g.getId());
        dto.setNom(g.getNom());
        dto.setDateCreation(g.getDateCreation());
        dto.setTrajetId(g.getTrajet() != null ? g.getTrajet().getId() : null);
        dto.setAdminId(g.getAdmin() != null ? g.getAdmin().getId() : null);
        dto.setAdminNom(g.getAdmin() != null ? g.getAdmin().getNom() : null);
        dto.setAdminPrenom(g.getAdmin() != null ? g.getAdmin().getPrenom() : null);
        dto.setMembres(g.getMembres().stream()
                .map(m -> new MembreDto(m.getId(), m.getNom(), m.getPrenom(), m.getPhotoUrl()))
                .toList());
        return dto;
    }
    public List<GroupeDto> getGroupesByUtilisateur(Long userId) {
        return groupeRepository.findAllByUtilisateur(userId).stream()
                .map(this::toDto)
                .toList();
    }
}