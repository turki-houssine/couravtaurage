package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {

    // Historique complet entre 2 utilisateurs, du plus ancien au plus récent
    @Query("SELECT m FROM Message m " +
            "WHERE (m.expediteur.id = :userId1 AND m.destinataire.id = :userId2) " +
            "   OR (m.expediteur.id = :userId2 AND m.destinataire.id = :userId1) " +
            "ORDER BY m.dateEnvoi ASC")
    List<Message> findConversation(@Param("userId1") Long userId1, @Param("userId2") Long userId2);

    // Tous les messages où l'utilisateur est impliqué (pour construire la liste des conversations)
    @Query("SELECT m FROM Message m " +
            "WHERE m.expediteur.id = :userId OR m.destinataire.id = :userId " +
            "ORDER BY m.dateEnvoi DESC")
    List<Message> findAllByUtilisateur(@Param("userId") Long userId);

    long countByDestinataireIdAndExpediteurIdAndEstLuFalse(Long destinataireId, Long expediteurId);

    long countByDestinataireIdAndEstLuFalse(Long destinataireId);

    @Modifying
    @Query("UPDATE Message m SET m.estLu = true " +
            "WHERE m.destinataire.id = :destinataireId AND m.expediteur.id = :expediteurId AND m.estLu = false")
    void marquerConversationCommeLue(@Param("destinataireId") Long destinataireId, @Param("expediteurId") Long expediteurId);
    void deleteByExpediteurIdOrDestinataireId(Long expediteurId, Long destinataireId);
    List<Message> findByExpediteurId(Long expediteurId);
    List<Message> findByDestinataireId(Long destinataireId);

}