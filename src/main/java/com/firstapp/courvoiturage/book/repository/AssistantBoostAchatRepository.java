package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.AssistantBoostAchat;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AssistantBoostAchatRepository extends JpaRepository<AssistantBoostAchat, Long> {

    /** Verrouille la ligne : évite qu'un paiement confirmé deux fois (webhook + retour) crédite deux fois. */



    List<AssistantBoostAchat> findByUtilisateurIdOrderByDateAchatDesc(Long utilisateurId);

    @Query(value = "SELECT * FROM assistant_boost_achats WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<AssistantBoostAchat> findByIdForUpdate(@Param("id") Long id);
}