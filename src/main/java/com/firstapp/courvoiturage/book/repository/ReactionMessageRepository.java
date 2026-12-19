package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.ReactionMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReactionMessageRepository extends JpaRepository<ReactionMessage, Long> {

    Optional<ReactionMessage> findByMessageIdAndUtilisateurId(Long messageId, Long utilisateurId);

    List<ReactionMessage> findByMessageIdOrderByIdAsc(Long messageId);

    // Toutes les réactions d'une page de messages, en une seule requête
    @Query("SELECT r FROM ReactionMessage r WHERE r.message.id IN :ids ORDER BY r.id ASC")
    List<ReactionMessage> findByMessageIds(@Param("ids") Collection<Long> ids);
}
