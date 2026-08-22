package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.RefreshToken;
import com.firstapp.courvoiturage.book.entity.Utilisateur;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByToken(String token);

    Optional<RefreshToken> findByUtilisateur(Utilisateur utilisateur);

    @Modifying
    @Transactional
    @Query("DELETE FROM RefreshToken r WHERE r.utilisateur = :utilisateur")
    void deleteByUtilisateur(Utilisateur utilisateur);
}