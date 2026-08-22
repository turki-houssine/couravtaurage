package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.Assistantmessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface Assistantmessagerepository extends JpaRepository<Assistantmessage, Long> {
    List<Assistantmessage> findByConversationIdOrderByDateEnvoiAsc(Long conversationId);
}