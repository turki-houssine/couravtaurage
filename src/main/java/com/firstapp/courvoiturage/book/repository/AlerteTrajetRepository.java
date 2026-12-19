package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.AlerteTrajet;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

public interface AlerteTrajetRepository extends JpaRepository<AlerteTrajet, Long> {

    List<AlerteTrajet> findByUtilisateurIdOrderByDateCreationDesc(Long utilisateurId);

    long countByUtilisateurId(Long utilisateurId);

    // Alertes encore utiles (sans date, ou date pas encore passée)
    @Query("SELECT a FROM AlerteTrajet a WHERE a.date IS NULL OR a.date >= :aujourdhui")
    List<AlerteTrajet> findActives(@Param("aujourdhui") LocalDate aujourdhui);

    @Modifying
    @Transactional
    @Query("DELETE FROM AlerteTrajet a WHERE a.date IS NOT NULL AND a.date < :aujourdhui")
    int supprimerPerimees(@Param("aujourdhui") LocalDate aujourdhui);
}
