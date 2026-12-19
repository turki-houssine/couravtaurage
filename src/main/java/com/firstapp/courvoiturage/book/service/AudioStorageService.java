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

    // "local" = disque du serveur (développement), "supabase" = Supabase Storage (production)
    @Value("${app.storage.mode:local}")
    private String modeStockage;

    private final SupabaseStorageService supabaseStorageService;

    public AudioStorageService(SupabaseStorageService supabaseStorageService) {
        this.supabaseStorageService = supabaseStorageService;
    }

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

        String nomFichier = UUID.randomUUID() + "." + extension;

        try {
            // Production : Supabase Storage → URL publique complète (https://...),
            // lisible directement par la balise <audio> (Supabase gère le streaming "Range").
            if ("supabase".equalsIgnoreCase(modeStockage)) {
                return supabaseStorageService.envoyer(
                        "messages-vocaux/" + nomFichier,
                        fichier.getBytes(),
                        contentTypeAudio(extension));
            }

            // Développement : disque local (comportement d'origine)
            Path dossier = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(dossier);

            Path cible = dossier.resolve(nomFichier);

            Files.copy(fichier.getInputStream(), cible);

            // URL relative servie par AudioController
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

    private String contentTypeAudio(String extension) {
        return switch (extension.toLowerCase()) {
            case "webm" -> "audio/webm";
            case "mp3" -> "audio/mpeg";
            case "wav" -> "audio/wav";
            case "m4a" -> "audio/mp4";
            case "ogg" -> "audio/ogg";
            case "aac" -> "audio/aac";
            default -> "application/octet-stream";
        };
    }

    public Path getCheminFichier(String nomFichier) {
        return Paths.get(uploadDir).toAbsolutePath().normalize().resolve(nomFichier);
    }
}
