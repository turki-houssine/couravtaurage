package com.firstapp.courvoiturage.book.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "cgu_acceptance")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CguAcceptance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "anonymous_id")
    private String anonymousId;

    @Column(name = "user_email")
    private String userEmail;

    @Column(nullable = false)
    private String version; // ex: "2.1"

    @Column(nullable = false)
    private LocalDateTime dateAcceptation;

    private String ipAdresse; // utile en cas de litige
}