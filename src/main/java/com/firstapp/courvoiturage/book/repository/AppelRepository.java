package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.Appel;
import com.firstapp.courvoiturage.book.entity.StatutAppel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AppelRepository extends JpaRepository<Appel, Long> {

    Optional<Appel> findFirstByDestinataireIdAndStatutOrderByDateCreationDesc(Long destinataireId, StatutAppel statut);

    List<Appel> findByStatutAndDateCreationBefore(StatutAppel statut, LocalDateTime limite);

    List<Appel> findByStatutAndDateReponseBefore(StatutAppel statut, LocalDateTime limite);

    // Appels encore actifs (qui sonnent ou en cours) d'un utilisateur, dans un sens ou dans l'autre
    @Query("SELECT a FROM Appel a WHERE a.statut IN :statuts " +
            "AND (a.appelant.id = :userId OR a.destinataire.id = :userId)")
    List<Appel> findActifsDe(@Param("userId") Long userId, @Param("statuts") Collection<StatutAppel> statuts);
}
