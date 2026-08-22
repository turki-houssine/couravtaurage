package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.Assistantconversation;
import com.firstapp.courvoiturage.book.entity.Assistantconversation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface Assistantconversationrepository extends JpaRepository<Assistantconversation, Long> {
    List<Assistantconversation> findByUtilisateurIdOrderByDateCreationDesc(Long utilisateurId);

    List<Assistantconversation> findByUtilisateurIdOrderByIdDesc(Long utilisateurId);
}