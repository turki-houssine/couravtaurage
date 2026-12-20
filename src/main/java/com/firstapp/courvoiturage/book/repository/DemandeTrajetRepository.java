package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.DemandeTrajet;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface DemandeTrajetRepository extends JpaRepository<DemandeTrajet, Long> {
    List<DemandeTrajet> findByDateGreaterThanEqualOrderByDateAsc(LocalDate date);
    List<DemandeTrajet> findByPassagerIdOrderByDateAsc(Long passagerId);
    long countByPassagerIdAndDateGreaterThanEqual(Long passagerId, LocalDate date);
    List<DemandeTrajet> findByDate(LocalDate date);
}
