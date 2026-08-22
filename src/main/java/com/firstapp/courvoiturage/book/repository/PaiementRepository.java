package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.Paiement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaiementRepository extends JpaRepository<Paiement, Long> {

    List<Paiement> findByUtilisateurId(Long utilisateurId);

    List<Paiement> findByTrajetId(Long trajetId);

}