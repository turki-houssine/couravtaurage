package com.firstapp.courvoiturage.book.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Data
public class MessageGroupe {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(columnDefinition = "TEXT")
    private String contenu;

    private LocalDateTime dateEnvoi;

    @ManyToOne
    @JoinColumn(name = "groupe_id")
    @JsonIgnore
    private Groupe groupe;

    @ManyToOne
    @JoinColumn(name = "auteur_id")
    private Utilisateur auteur;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TypeMessage typeMessage = TypeMessage.TEXTE;

    private String audioUrl;
    private Integer dureeAudio;

    // URL Cloudinary de la photo ou de la vidéo (null pour les autres types)
    @Column(length = 1000)
    private String mediaUrl;
    @PrePersist
    public void prePersist() {
        if (this.dateEnvoi == null) {
            this.dateEnvoi = LocalDateTime.now();
        }
    }
}