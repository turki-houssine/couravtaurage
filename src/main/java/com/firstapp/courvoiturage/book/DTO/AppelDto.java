package com.firstapp.courvoiturage.book.DTO;

import com.firstapp.courvoiturage.book.entity.StatutAppel;
import com.firstapp.courvoiturage.book.entity.TypeAppel;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
public class AppelDto {
    private Long id;
    private TypeAppel type;
    private StatutAppel statut;

    private Long appelantId;
    private String appelantNom;
    private String appelantPrenom;
    private String appelantPhotoUrl;

    private Long destinataireId;
    private String destinataireNom;
    private String destinatairePrenom;
    private String destinatairePhotoUrl;

    private LocalDateTime dateCreation;
    private LocalDateTime dateReponse;
    private LocalDateTime dateFin;

    // Infos pour rejoindre le canal Agora (remplies seulement pour l'appelant au départ
    // et pour le destinataire quand il décroche)
    private String canal;
    private String agoraAppId;
    private String agoraToken;   // null si le projet Agora est en mode test (sans certificat)
    private Integer agoraUid;
}
