package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.MessageGroupe;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MessageGroupeRepository extends JpaRepository<MessageGroupe, Long> {
    List<MessageGroupe> findByGroupeIdOrderByDateEnvoiAsc(Long groupeId);
    void deleteByGroupeId(Long groupeId);
}