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

    @Value("${app.upload.dir:uploads/photos-profil}")
    private String uploadDir;

    // "local" = disque du serveur (développement), "supabase" = Supabase Storage (production)
    @Value("${app.storage.mode:local}")
    private String modeStockage;

    private final SupabaseStorageService supabaseStorageService;

    public FileStorageService(SupabaseStorageService supabaseStorageService) {
        this.supabaseStorageService = supabaseStorageService;
    }

    public String sauvegarderPhoto(MultipartFile fichier) throws IOException {
        String contentType = fichier.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new RuntimeException("Le fichier doit être une image (jpg, png, etc.).");
        }

        String extension = getExtension(fichier.getOriginalFilename());
        String nomFichier = UUID.randomUUID().toString() + extension;

        // Production : envoi vers Supabase Storage → renvoie une URL publique complète (https://...)
        if (modeSupabase()) {
            return supabaseStorageService.envoyer("photos-profil/" + nomFichier, fichier.getBytes(), contentType);
        }

        // Développement : enregistrement sur le disque local (comportement d'origine)
        Path dossier = Paths.get(uploadDir);
        if (!Files.exists(dossier)) {
            Files.createDirectories(dossier);
        }

        Path cheminComplet = dossier.resolve(nomFichier);
        Files.copy(fichier.getInputStream(), cheminComplet, StandardCopyOption.REPLACE_EXISTING);

        return "/uploads/photos-profil/" + nomFichier;
    }

    public void supprimerAncienneFhoto(String photoUrl) {
        if (photoUrl == null || photoUrl.isBlank()) return;

        if (modeSupabase()) {
            supabaseStorageService.supprimer(photoUrl);
            return;
        }

        try {
            String nomFichier = photoUrl.substring(photoUrl.lastIndexOf("/") + 1);
            Path chemin = Paths.get(uploadDir).resolve(nomFichier);
            Files.deleteIfExists(chemin);
        } catch (IOException e) {
            System.err.println("Impossible de supprimer l'ancienne photo : " + e.getMessage());
        }
    }

    private boolean modeSupabase() {
        return "supabase".equalsIgnoreCase(modeStockage);
    }

    private String getExtension(String nomOriginal) {
        if (nomOriginal == null || !nomOriginal.contains(".")) {
            return ".jpg";
        }
        return nomOriginal.substring(nomOriginal.lastIndexOf("."));
    }
}
