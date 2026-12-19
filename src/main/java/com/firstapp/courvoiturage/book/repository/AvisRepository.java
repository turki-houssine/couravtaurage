package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.Avis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AvisRepository extends JpaRepository<Avis, Long> {
    List<Avis> findByDestinataireId(Long destinataireId);
    boolean existsByAuteurIdAndTrajetIdAndDestinataireId(Long auteurId, Long trajetId, Long destinataireId);
    @Modifying
    @Query("DELETE FROM Avis a WHERE a.trajet.id = :trajetId")
    void deleteByTrajetId(@Param("trajetId") Long trajetId);
    void deleteByAuteurIdOrDestinataireId(Long auteurId, Long destinataireId);
    Optional<Avis> findByAuteurIdAndTrajetIdAndDestinataireId(Long auteurId, Long trajetId, Long destinataireId);
    Optional<Avis> findByAuteurIdAndDestinataireIdAndTrajetId(Long auteurId, Long destinataireId, Long trajetId);
    // AvisRepository
    List<Avis> findByAuteurId(Long auteurId);
    List<Avis> findByTrajetId(Long trajetId);

}