package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.AssistantCredit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

public interface Assistantcreditrepository extends JpaRepository<AssistantCredit, Long> {

    Optional<AssistantCredit> findByUtilisateurId(Long utilisateurId);

    /** Ajoute des messages au solde. Renvoie 0 si l'utilisateur n'a pas encore de ligne. */
    @Transactional
    @Modifying
    @Query("update AssistantCredit c set c.solde = c.solde + :n where c.utilisateurId = :uid")
    int ajouter(@Param("uid") Long utilisateurId, @Param("n") int n);

    /** Consomme 1 message de façon atomique. Renvoie 0 si le solde est déjà à zéro. */
    @Transactional
    @Modifying
    @Query("update AssistantCredit c set c.solde = c.solde - 1 where c.utilisateurId = :uid and c.solde > 0")
    int consommerUn(@Param("uid") Long utilisateurId);
}