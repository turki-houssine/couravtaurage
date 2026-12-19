package com.firstapp.courvoiturage.book.DTO;

import com.firstapp.courvoiturage.book.entity.TypeMessage;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MessageGroupeDto {
    private Long id;
    private String contenu;
    private LocalDateTime dateEnvoi;

    private Long auteurId;
    private String auteurNom;
    private String auteurPrenom;
    private String auteurPhotoUrl;

    private TypeMessage typeMessage;
    private String audioUrl;
    private Integer dureeAudio;
    private String mediaUrl;
}