package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.Evenement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface EvenementRepository extends JpaRepository<Evenement, Long> {
    List<Evenement> findByDateGreaterThanEqualOrderByDateAsc(LocalDate date);
}
