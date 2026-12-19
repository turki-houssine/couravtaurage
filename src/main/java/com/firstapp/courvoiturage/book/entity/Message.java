package com.firstapp.courvoiturage.book.entity;
import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
@Entity
@Data
public class Message {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String contenu;
    private LocalDateTime dateEnvoi;
    private boolean estLu;

    @ManyToOne
    @JoinColumn(name = "expediteur_id")
    private Utilisateur expediteur;

    @ManyToOne
    @JoinColumn(name = "destinataire_id")
    private Utilisateur destinataire;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TypeMessage typeMessage = TypeMessage.TEXTE;

    private String audioUrl;      // chemin/URL du fichier audio (null si message texte)

    private Integer dureeAudio;

    // URL Cloudinary de la photo ou de la vidéo (null pour les autres types)
    @Column(length = 1000)
    private String mediaUrl;

    // « Vu » : date à laquelle le destinataire a lu le message
    private LocalDateTime dateLecture;

    // Réponse à un message précis (copie de l'aperçu : rien ne casse si l'original est supprimé)
    private Long reponseAId;
    @Column(length = 200)
    private String reponseApercu;
    private String reponseAuteurPrenom;
}

