package com.firstapp.courvoiturage.book.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.UUID;

@Service
public class AudioStorageService {

    @Value("${app.audio.upload-dir:uploads/messages-vocaux}")
    private String uploadDir;

    private static final List<String> EXTENSIONS_AUTORISEES = List.of("mp3", "wav", "m4a", "ogg", "webm", "aac");
    private static final long TAILLE_MAX_OCTETS = 10 * 1024 * 1024; // 10 Mo

    public String enregistrerFichierAudio(MultipartFile fichier) {
        if (fichier == null || fichier.isEmpty()) {
            throw new RuntimeException("Le fichier audio est vide.");
        }

        if (fichier.getSize() > TAILLE_MAX_OCTETS) {
            throw new RuntimeException("Le fichier audio dépasse la taille maximale autorisée (10 Mo).");
        }

        String nomOriginal = StringUtils.cleanPath(fichier.getOriginalFilename() != null ? fichier.getOriginalFilename() : "");
        String extension = getExtension(nomOriginal);

        if (!EXTENSIONS_AUTORISEES.contains(extension.toLowerCase())) {
            throw new RuntimeException("Format audio non supporté. Formats acceptés : " + EXTENSIONS_AUTORISEES);
        }

        try {
            Path dossier = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(dossier);

            String nomFichier = UUID.randomUUID() + "." + extension;
            Path cible = dossier.resolve(nomFichier);

            Files.copy(fichier.getInputStream(), cible);

            // URL relative servie par le contrôleur (voir mapping statique plus bas)
            return "/api/audio/" + nomFichier;

        } catch (IOException e) {
            throw new RuntimeException("Erreur lors de l'enregistrement du fichier audio.", e);
        }
    }

    private String getExtension(String nomFichier) {
        int index = nomFichier.lastIndexOf('.');
        if (index == -1 || index == nomFichier.length() - 1) {
            throw new RuntimeException("Le fichier audio doit avoir une extension valide.");
        }
        return nomFichier.substring(index + 1);
    }

    public Path getCheminFichier(String nomFichier) {
        return Paths.get(uploadDir).toAbsolutePath().normalize().resolve(nomFichier);
    }
}