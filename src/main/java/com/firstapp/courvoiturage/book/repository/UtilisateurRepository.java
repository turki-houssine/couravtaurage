package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.Utilisateur;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
@Repository
public interface UtilisateurRepository  extends JpaRepository<Utilisateur,Long> {
    boolean existsByEmail(String email);
    Optional<Utilisateur> findByEmail(String email);
    Optional<Utilisateur> findById(Long id);
    @Query("SELECT u FROM Utilisateur u JOIN u.amis a WHERE a.id = :userId")
    List<Utilisateur> findAmisInverse(@Param("userId") Long userId);
    Optional<Utilisateur> findByTokenVerification(String token);

    // 📊 Statistiques admin
    @org.springframework.data.jpa.repository.Query("SELECT u.dateInscription, COUNT(u) FROM Utilisateur u " +
            "WHERE u.dateInscription >= :depuis GROUP BY u.dateInscription ORDER BY u.dateInscription")
    java.util.List<Object[]> inscriptionsParJour(@org.springframework.data.repository.query.Param("depuis") java.time.LocalDate depuis);

    long countByDateInscriptionAfter(java.time.LocalDate date);

    // 🎁 Parrainage
    Optional<Utilisateur> findByCodeParrainage(String codeParrainage);
    void deleteById(Long id);
    Optional<Utilisateur> findByResetPasswordToken(String token);

    @Query("""
        SELECT u FROM Utilisateur u
        WHERE LOWER(u.nom) LIKE LOWER(CONCAT(:motCle, '%'))
           OR LOWER(u.prenom) LIKE LOWER(CONCAT(:motCle, '%'))
           OR LOWER(CONCAT(u.prenom, ' ', u.nom)) LIKE LOWER(CONCAT(:motCle, '%'))
           OR LOWER(CONCAT(u.nom, ' ', u.prenom)) LIKE LOWER(CONCAT(:motCle, '%'))
        ORDER BY u.nom ASC, u.prenom ASC
        """)
    Page<Utilisateur> rechercherParNomOuPrenom(@Param("motCle") String motCle, Pageable pageable);
}
