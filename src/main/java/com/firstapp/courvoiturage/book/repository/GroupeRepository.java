package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.Groupe;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface GroupeRepository extends JpaRepository<Groupe, Long> {
    Optional<Groupe> findByTrajetId(Long trajetId);
    void deleteByTrajetId(Long trajetId);
    // 👇 AJOUT : tous les groupes où l'utilisateur est admin OU membre
    @Query("SELECT DISTINCT g FROM Groupe g LEFT JOIN g.membres m " +
            "WHERE g.admin.id = :userId OR m.id = :userId")
    List<Groupe> findAllByUtilisateur(@Param("userId") Long userId);
}