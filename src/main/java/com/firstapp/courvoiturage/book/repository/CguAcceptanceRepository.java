package com.firstapp.courvoiturage.book.repository;


import com.firstapp.courvoiturage.book.entity.CguAcceptance;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface CguAcceptanceRepository extends JpaRepository<CguAcceptance, Long> {
    Optional<CguAcceptance> findTopByUserEmailOrderByDateAcceptationDesc(String userEmail);
    Optional<CguAcceptance> findTopByAnonymousIdOrderByDateAcceptationDesc(String anonymousId);
}