package com.firstapp.courvoiturage.book.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "cookie_preferences")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CookiePreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "anonymous_id", unique = true)
    private String anonymousId; // généré côté client (localStorage)

    @Column(name = "user_email")
    private String userEmail; // rempli dès que l'utilisateur se connecte

    @Column(nullable = false)
    private boolean essential = true; // toujours true, non désactivable

    @Column(nullable = false)
    private boolean analytics = false;

    @Column(nullable = false)
    private boolean marketing = false;

    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    public void touch() {
        this.updatedAt = LocalDateTime.now();
    }
}