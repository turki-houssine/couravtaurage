package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.AssistantBoostOffre;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AssistantBoostOffreRepository extends JpaRepository<AssistantBoostOffre, Long> {

    Optional<AssistantBoostOffre> findBySlot(Long slot);
}