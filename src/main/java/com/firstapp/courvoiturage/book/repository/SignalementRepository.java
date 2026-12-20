package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.Signalement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface SignalementRepository extends JpaRepository<Signalement, Long> {
    List<Signalement> findAllByOrderByDateCreationDesc();
    long countByStatut(Signalement.Statut statut);
    boolean existsByAuteurIdAndUtilisateurSignaleIdAndDateCreationAfter(Long auteurId, Long signaleId, LocalDateTime apres);
    boolean existsByAuteurIdAndTrajetIdAndDateCreationAfter(Long auteurId, Long trajetId, LocalDateTime apres);
}
