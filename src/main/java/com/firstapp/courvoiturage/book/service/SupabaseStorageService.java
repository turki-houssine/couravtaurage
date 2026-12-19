package com.firstapp.courvoiturage.book.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Stockage des fichiers (photos de profil, messages vocaux) dans Supabase Storage.
 *
 * Utilisé quand app.storage.mode=supabase (production sur Render/Koyeb, où le disque
 * du serveur est temporaire et effacé à chaque redémarrage).
 *
 * Le bucket doit être PUBLIC dans Supabase : les URL renvoyées sont directement lisibles
 * par le navigateur (et Supabase gère les requêtes "Range" pour la lecture des audios).
 */
@Service
public class SupabaseStorageService {

    private static final Logger log = LoggerFactory.getLogger(SupabaseStorageService.class);

    @Value("${app.supabase.url:}")
    private String supabaseUrl;

    // Clé "service_role" (secrète, uniquement côté backend — jamais dans Angular)
    @Value("${app.supabase.service-key:}")
    private String serviceKey;

    @Value("${app.supabase.bucket:courvoiturage}")
    private String bucket;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    /**
     * Envoie un fichier dans le bucket et renvoie son URL publique.
     *
     * @param chemin      chemin dans le bucket, ex. "photos-profil/uuid.jpg"
     * @param contenu     octets du fichier
     * @param contentType type MIME, ex. "image/jpeg"
     */
    public String envoyer(String chemin, byte[] contenu, String contentType) throws IOException {
        verifierConfiguration();

        HttpRequest requete = authentifier(HttpRequest.newBuilder())
                .uri(URI.create(base() + "/storage/v1/object/" + bucket + "/" + chemin))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", contentType != null ? contentType : "application/octet-stream")
                .header("x-upsert", "true")
                .POST(HttpRequest.BodyPublishers.ofByteArray(contenu))
                .build();

        try {
            HttpResponse<String> reponse = httpClient.send(requete, HttpResponse.BodyHandlers.ofString());
            if (reponse.statusCode() < 200 || reponse.statusCode() >= 300) {
                throw new IOException("Supabase Storage a refusé l'envoi (HTTP " + reponse.statusCode() + ") : " + reponse.body());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Envoi vers Supabase Storage interrompu.", e);
        }

        return urlPublique(chemin);
    }

    /**
     * Supprime un fichier à partir de son URL publique (ou de son chemin dans le bucket).
     * Ne lève jamais d'exception : un échec de suppression ne doit pas bloquer l'utilisateur.
     */
    public void supprimer(String urlOuChemin) {
        if (urlOuChemin == null || urlOuChemin.isBlank() || !estConfigure()) return;

        String chemin = extraireChemin(urlOuChemin);
        if (chemin == null) return; // pas un fichier de notre bucket (ex. ancienne photo locale)

        HttpRequest requete = authentifier(HttpRequest.newBuilder())
                .uri(URI.create(base() + "/storage/v1/object/" + bucket + "/" + chemin))
                .timeout(Duration.ofSeconds(20))
                .DELETE()
                .build();
        try {
            HttpResponse<String> reponse = httpClient.send(requete, HttpResponse.BodyHandlers.ofString());
            if (reponse.statusCode() >= 300) {
                log.warn("Suppression Supabase échouée (HTTP {}) pour {} : {}", reponse.statusCode(), chemin, reponse.body());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.warn("Impossible de supprimer {} dans Supabase : {}", chemin, e.getMessage());
        }
    }

    public String urlPublique(String chemin) {
        return base() + "/storage/v1/object/public/" + bucket + "/" + chemin;
    }

    private String extraireChemin(String urlOuChemin) {
        String prefixe = "/storage/v1/object/public/" + bucket + "/";
        int index = urlOuChemin.indexOf(prefixe);
        if (index >= 0) {
            return urlOuChemin.substring(index + prefixe.length());
        }
        if (urlOuChemin.startsWith("http") || urlOuChemin.startsWith("/")) {
            return null;
        }
        return urlOuChemin;
    }

    private boolean estConfigure() {
        return supabaseUrl != null && !supabaseUrl.isBlank()
                && serviceKey != null && !serviceKey.isBlank();
    }

    private void verifierConfiguration() {
        if (!estConfigure()) {
            throw new IllegalStateException(
                    "Supabase Storage n'est pas configuré : définissez SUPABASE_URL et SUPABASE_SERVICE_KEY.");
        }
    }

    /**
     * Ajoute les en-têtes d'authentification Supabase.
     * - Ancienne clé "service_role" (JWT, commence par "eyJ") : apikey + Authorization: Bearer.
     * - Nouvelle clé secrète ("sb_secret_...") : uniquement l'en-tête apikey.
     */
    private HttpRequest.Builder authentifier(HttpRequest.Builder builder) {
        String cle = serviceKey.trim();
        builder.header("apikey", cle);
        if (cle.startsWith("eyJ")) {
            builder.header("Authorization", "Bearer " + cle);
        }
        return builder;
    }

    private String base() {
        return supabaseUrl.endsWith("/") ? supabaseUrl.substring(0, supabaseUrl.length() - 1) : supabaseUrl;
    }
}
