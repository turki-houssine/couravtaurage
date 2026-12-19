package com.firstapp.courvoiturage.book.DTO;

import com.firstapp.courvoiturage.book.entity.TypeMessage;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Message photo / vidéo : le fichier est déjà envoyé sur Cloudinary par le navigateur,
 * le backend n'enregistre que l'URL. L'expéditeur vient toujours du JWT.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MediaMessageCreateDto {
    private Long destinataireId;   // conversation privée
    private Long groupeId;         // discussion de groupe
    private TypeMessage typeMessage; // IMAGE ou VIDEO
    private String mediaUrl;       // secure_url renvoyée par Cloudinary
    private Integer dureeMedia;    // durée de la vidéo en secondes (optionnel)
    private String legende;        // texte facultatif sous la photo / vidéo
}
