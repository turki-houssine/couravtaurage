package com.firstapp.courvoiturage.book.DTO;

import com.firstapp.courvoiturage.book.entity.TypeMessage;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MessageDto {
    private Long id;
    private String contenu;
    private LocalDateTime dateEnvoi;
    private boolean estLu;
    private Long expediteurId;
    private String expediteurNom;
    private String expediteurPrenom;
    private Long destinataireId;
    private String destinataireNom;
    private String destinatairePrenom;

    private TypeMessage typeMessage;
    private String audioUrl;
    private Integer dureeAudio;
    private String mediaUrl;

    private LocalDateTime dateLecture;
    private Long reponseAId;
    private String reponseApercu;
    private String reponseAuteurPrenom;
    private List<ReactionDto> reactions = new ArrayList<>();
}