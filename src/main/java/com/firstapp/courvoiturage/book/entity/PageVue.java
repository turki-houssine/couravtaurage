package com.firstapp.courvoiturage.book.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Entity
@Table(name = "page_vue")
@Getter
@Setter
public class PageVue {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String page;

    private Long utilisateurId;

    @Column(name = "date_vue", nullable = false)
    private LocalDateTime dateVue = LocalDateTime.now();
}