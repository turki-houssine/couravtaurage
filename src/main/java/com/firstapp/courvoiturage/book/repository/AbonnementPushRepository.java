package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.AbonnementPush;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface AbonnementPushRepository extends JpaRepository<AbonnementPush, Long> {
    List<AbonnementPush> findByUtilisateurId(Long utilisateurId);
    Optional<AbonnementPush> findByEndpoint(String endpoint);

    @Transactional
    void deleteByEndpoint(String endpoint);
}
