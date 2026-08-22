package com.firstapp.courvoiturage.book.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Service
public class FileStorageService {

    @Value("${app.upload.dir}")
    private String uploadDir;

public String sauvegarderPhoto(MultipartFile fichier) throws IOException {
    String contentType = fichier.getContentType();
    if (contentType == null || !contentType.startsWith("image/")) {
        throw new RuntimeException("Le fichier doit être une image (jpg, png, etc.).");
    }

    Path dossier = Paths.get(uploadDir);
    if (!Files.exists(dossier)) {
        Files.createDirectories(dossier);
    }

    String extension = getExtension(fichier.getOriginalFilename());
    String nomFichier = UUID.randomUUID().toString() + extension;

    Path cheminComplet = dossier.resolve(nomFichier);
    Files.copy(fichier.getInputStream(), cheminComplet, StandardCopyOption.REPLACE_EXISTING);

    return "/uploads/photos-profil/" + nomFichier;
}

    public void supprimerAncienneFhoto(String photoUrl) {
        if (photoUrl == null || photoUrl.isBlank()) return;

        try {
            String nomFichier = photoUrl.substring(photoUrl.lastIndexOf("/") + 1);
            Path chemin = Paths.get(uploadDir).resolve(nomFichier);
            Files.deleteIfExists(chemin);
        } catch (IOException e) {
            System.err.println("Impossible de supprimer l'ancienne photo : " + e.getMessage());
        }
    }

    private String getExtension(String nomOriginal) {
        if (nomOriginal == null || !nomOriginal.contains(".")) {
            return ".jpg";
        }
        return nomOriginal.substring(nomOriginal.lastIndexOf("."));
    }
}