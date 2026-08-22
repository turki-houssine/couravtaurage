package com.firstapp.courvoiturage.book.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@Table(name = "assistant_messages")
public class Assistantmessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "conversation_id")
    private Assistantconversation conversation;

    @Enumerated(EnumType.STRING)
    private RoleMessage role;

    @Column(columnDefinition = "TEXT")
    private String contenu;

    // Rempli uniquement pour les messages de type TOOL (résultat d'un outil exécuté)
    private String toolCallId;
    private String toolName;

    private LocalDateTime dateEnvoi;

    @PrePersist
    public void prePersist() {
        if (dateEnvoi == null) {
            dateEnvoi = LocalDateTime.now();
        }
    }

    public enum RoleMessage {
        USER, ASSISTANT, TOOL
    }
}