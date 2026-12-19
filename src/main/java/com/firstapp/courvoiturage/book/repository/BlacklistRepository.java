package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.Blacklist;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BlacklistRepository extends JpaRepository<Blacklist, Long> {

    boolean existsByUtilisateurIdAndUtilisateurBloqueId(Long utilisateurId, Long utilisateurBloqueId);

    List<Blacklist> findByUtilisateurIdOrderByDateBlocageDesc(Long utilisateurId);

    void deleteByUtilisateurIdAndUtilisateurBloqueId(Long utilisateurId, Long utilisateurBloqueId);
}