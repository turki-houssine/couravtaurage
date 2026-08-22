package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.entity.DemandeAmi;
import com.firstapp.courvoiturage.book.entity.StatutDemande;
import com.firstapp.courvoiturage.book.entity.Utilisateur;
import com.firstapp.courvoiturage.book.repository.DemandeAmiRepository;
import com.firstapp.courvoiturage.book.repository.UtilisateurRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class DemandeAmiService {

    @Autowired
    private DemandeAmiRepository demandeAmiRepository;

    @Autowired
    private UtilisateurRepository utilisateurRepository;

    public DemandeAmi envoyer(Long expediteurId, Long destinataireId) {

        if (expediteurId.equals(destinataireId)) {
            throw new RuntimeException("Vous ne pouvez pas vous ajouter vous-même.");
        }

        Utilisateur expediteur = utilisateurRepository.findById(expediteurId)
                .orElseThrow(() -> new RuntimeException("Expéditeur introuvable."));

        Utilisateur destinataire = utilisateurRepository.findById(destinataireId)
                .orElseThrow(() -> new RuntimeException("Destinataire introuvable."));

        // 👇 vérifie les doublons dans les 2 sens (A→B et B→A)
        // 👇 CHANGE Optional par List
        List<DemandeAmi> existeDejaAB = demandeAmiRepository
                .findByExpediteurIdAndDestinataireId(expediteurId, destinataireId);
        List<DemandeAmi> existeDejaBA = demandeAmiRepository
                .findByExpediteurIdAndDestinataireId(destinataireId, expediteurId);

        if (!existeDejaAB.isEmpty() || !existeDejaBA.isEmpty()) {
            DemandeAmi existante = !existeDejaAB.isEmpty()
                    ? existeDejaAB.get(0)
                    : existeDejaBA.get(0);

            if (existante.getStatut() == StatutDemande.EN_ATTENTE) {
                throw new RuntimeException("Une demande est déjà en attente.");
            }
            if (existante.getStatut() == StatutDemande.ACCEPTEE) {
                throw new RuntimeException("Vous êtes déjà amis.");
            }
        }

        DemandeAmi demande = new DemandeAmi();
        demande.setExpediteur(expediteur);
        demande.setDestinataire(destinataire);
        demande.setStatut(StatutDemande.EN_ATTENTE);
        demande.setDateEnvoi(LocalDateTime.now());

        return demandeAmiRepository.save(demande);
    }

    public List<DemandeAmi> getDemandesRecues(Long utilisateurId) {
        return demandeAmiRepository.findByDestinataireIdAndStatut(utilisateurId, StatutDemande.EN_ATTENTE);
    }

    public DemandeAmi repondre(Long demandeId, boolean accepter) {
        DemandeAmi demande = demandeAmiRepository.findById(demandeId)
                .orElseThrow(() -> new RuntimeException("Demande introuvable."));

        if (demande.getStatut() != StatutDemande.EN_ATTENTE) {
            throw new RuntimeException("Cette demande a déjà été traitée.");
        }

        demande.setStatut(accepter ? StatutDemande.ACCEPTEE : StatutDemande.REFUSEE);
        demandeAmiRepository.save(demande);

        // 👇 AJOUTE — remplit la table amitie si accepté
        if (accepter) {
            Utilisateur expediteur = demande.getExpediteur();
            Utilisateur destinataire = demande.getDestinataire();

            if (!expediteur.getAmis().contains(destinataire)) {
                expediteur.getAmis().add(destinataire);
                utilisateurRepository.save(expediteur);
            }
            if (!destinataire.getAmis().contains(expediteur)) {
                destinataire.getAmis().add(expediteur);
                utilisateurRepository.save(destinataire);
            }
        }

        return demande;
    }
    @Transactional
    public void supprimerAmitie(Long userId1, Long userId2) {
        Utilisateur user1 = utilisateurRepository.findById(userId1)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));
        Utilisateur user2 = utilisateurRepository.findById(userId2)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));

        // 👇 1. Supprime la relation dans la table amitie (dans les 2 sens)
        user1.getAmis().remove(user2);
        user2.getAmis().remove(user1);
        utilisateurRepository.save(user1);
        utilisateurRepository.save(user2);

        // 👇 2. Supprime la demande d'ami ACCEPTEE entre les 2 (dans les 2 sens)
        List<DemandeAmi> demandesAB = demandeAmiRepository
                .findByExpediteurIdAndDestinataireId(userId1, userId2);
        List<DemandeAmi> demandesBA = demandeAmiRepository
                .findByExpediteurIdAndDestinataireId(userId2, userId1);

        demandesAB.stream()
                .filter(d -> d.getStatut() == StatutDemande.ACCEPTEE)
                .forEach(d -> demandeAmiRepository.delete(d));

        demandesBA.stream()
                .filter(d -> d.getStatut() == StatutDemande.ACCEPTEE)
                .forEach(d -> demandeAmiRepository.delete(d));
    }
    public List<DemandeAmi> getDemandesEnvoyees(Long expediteurId) {
        return demandeAmiRepository.findByExpediteurId(expediteurId);
    }
    public void supprimerDemande(Long demandeId) {
        if (!demandeAmiRepository.existsById(demandeId)) {
            throw new RuntimeException("Demande introuvable.");
        }
        demandeAmiRepository.deleteById(demandeId);
    }
}