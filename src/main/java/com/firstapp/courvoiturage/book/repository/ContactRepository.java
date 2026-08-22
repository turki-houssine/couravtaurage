package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.Contact;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ContactRepository extends JpaRepository<Contact, Long> {

    // 👇 utile plus tard pour une page admin "Messages de contact"
    List<Contact> findAllByOrderByDateEnvoiDesc();

    List<Contact> findByTraiteFalseOrderByDateEnvoiDesc();
}