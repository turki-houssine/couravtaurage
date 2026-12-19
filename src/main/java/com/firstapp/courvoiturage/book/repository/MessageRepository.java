package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.Message;
import org.springframework.data.domain.Pageable;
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

    // ── Performance ──

    // Les N messages les plus récents d'une conversation (du plus récent au plus ancien)
    @Query("SELECT m FROM Message m JOIN FETCH m.expediteur JOIN FETCH m.destinataire " +
            "WHERE (m.expediteur.id = :userId1 AND m.destinataire.id = :userId2) " +
            "   OR (m.expediteur.id = :userId2 AND m.destinataire.id = :userId1) " +
            "ORDER BY m.id DESC")
    List<Message> findConversationRecente(@Param("userId1") Long userId1,
                                          @Param("userId2") Long userId2,
                                          Pageable page);

    // Les N messages plus anciens que le message "avantId" (bouton « messages précédents »)
    @Query("SELECT m FROM Message m JOIN FETCH m.expediteur JOIN FETCH m.destinataire " +
            "WHERE ((m.expediteur.id = :userId1 AND m.destinataire.id = :userId2) " +
            "    OR (m.expediteur.id = :userId2 AND m.destinataire.id = :userId1)) " +
            "AND m.id < :avantId " +
            "ORDER BY m.id DESC")
    List<Message> findConversationAvant(@Param("userId1") Long userId1,
                                        @Param("userId2") Long userId2,
                                        @Param("avantId") Long avantId,
                                        Pageable page);

    // Le dernier message de chaque conversation, en UNE seule requête (au lieu de tout charger)
    @Query("SELECT m FROM Message m JOIN FETCH m.expediteur JOIN FETCH m.destinataire " +
            "WHERE m.id IN (" +
            "  SELECT MAX(m2.id) FROM Message m2 " +
            "  WHERE m2.expediteur.id = :userId OR m2.destinataire.id = :userId " +
            "  GROUP BY CASE WHEN m2.expediteur.id = :userId THEN m2.destinataire.id ELSE m2.expediteur.id END" +
            ") ORDER BY m.id DESC")
    List<Message> findDerniersMessagesParConversation(@Param("userId") Long userId);

    // Nombre de messages non lus par expéditeur, en UNE seule requête
    @Query("SELECT m.expediteur.id, COUNT(m) FROM Message m " +
            "WHERE m.destinataire.id = :userId AND m.estLu = false " +
            "GROUP BY m.expediteur.id")
    List<Object[]> compterNonLusParExpediteur(@Param("userId") Long userId);

    long countByDestinataireIdAndExpediteurIdAndEstLuFalse(Long destinataireId, Long expediteurId);

    long countByDestinataireIdAndEstLuFalse(Long destinataireId);

    // Renvoie le nombre de messages passés en « lu » (0 = rien de nouveau)
    @Modifying
    @Query("UPDATE Message m SET m.estLu = true, m.dateLecture = :date " +
            "WHERE m.destinataire.id = :destinataireId AND m.expediteur.id = :expediteurId AND m.estLu = false")
    int marquerConversationCommeLue(@Param("destinataireId") Long destinataireId,
                                    @Param("expediteurId") Long expediteurId,
                                    @Param("date") java.time.LocalDateTime date);
    void deleteByExpediteurIdOrDestinataireId(Long expediteurId, Long destinataireId);
    List<Message> findByExpediteurId(Long expediteurId);
    List<Message> findByDestinataireId(Long destinataireId);

}