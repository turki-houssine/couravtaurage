package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.Message;
import com.firstapp.courvoiturage.book.entity.Utilisateur;
import com.firstapp.courvoiturage.book.entity.Vehicule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VehiculeRepository extends JpaRepository<Vehicule,Long> {
    Optional<Vehicule> findById(Long id);
    // 👇 un utilisateur peut avoir plusieurs véhicules
    List<Vehicule> findByProprietaireId(Long proprietaireId);

}
