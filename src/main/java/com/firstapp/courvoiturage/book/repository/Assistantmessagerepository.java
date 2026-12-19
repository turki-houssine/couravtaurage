package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.Assistantmessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;


public interface Assistantmessagerepository extends JpaRepository<Assistantmessage, Long> {
    List<Assistantmessage> findByConversationIdOrderByDateEnvoiAsc(Long conversationId);
    @Query("select count(m) from Assistantmessage m " +
            "where m.conversation.utilisateur.id = :userId " +
            "and m.role = :role and m.dateEnvoi >= :depuis")
    long compterMessagesDepuis(@Param("userId") Long userId,
                               @Param("role") Assistantmessage.RoleMessage role,
                               @Param("depuis") LocalDateTime depuis);

    Optional<Assistantmessage> findFirstByConversationIdAndRoleOrderByDateEnvoiDesc(
            Long conversationId, Assistantmessage.RoleMessage role);
    void deleteByConversationId(Long conversationId);
}