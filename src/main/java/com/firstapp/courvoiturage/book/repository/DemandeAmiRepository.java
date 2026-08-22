package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.DemandeAmi;
import com.firstapp.courvoiturage.book.entity.StatutDemande;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DemandeAmiRepository extends JpaRepository<DemandeAmi, Long> {

    // 👇 cherche une demande existante entre 2 utilisateurs, dans un sens OU l'autre


    // 👇 toutes les demandes reçues par un utilisateur, avec un statut donné
    List<DemandeAmi> findByDestinataireIdAndStatut(Long destinataireId, StatutDemande statut);

    List<DemandeAmi> findByDestinataireId(Long destinataireId);
    List<DemandeAmi> findByExpediteurIdAndDestinataireId(Long expediteurId, Long destinataireId);
    List<DemandeAmi> findByExpediteurId(Long expediteurId);
    void deleteByExpediteurIdOrDestinataireId(Long expediteurId, Long destinataireId);
}