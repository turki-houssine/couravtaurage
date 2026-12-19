package com.firstapp.courvoiturage.book.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

/** Réaction (👍 ❤️ 😂 …) d'un utilisateur sur un message privé. Une seule réaction par personne et par message. */
@Entity
@Table(name = "reaction_message",
        uniqueConstraints = @UniqueConstraint(name = "uk_reaction_message_utilisateur",
                columnNames = {"message_id", "utilisateur_id"}))
@Data
public class ReactionMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Si le message ou l'utilisateur est supprimé, ses réactions partent avec
    @ManyToOne(optional = false)
    @JoinColumn(name = "message_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Message message;

    @ManyToOne(optional = false)
    @JoinColumn(name = "utilisateur_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Utilisateur utilisateur;

    @Column(nullable = false, length = 16)
    private String emoji;

    private LocalDateTime date;
}
