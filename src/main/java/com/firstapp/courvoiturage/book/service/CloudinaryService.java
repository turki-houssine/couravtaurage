package com.firstapp.courvoiturage.book.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Cloudinary en "upload signé" :
 *  1. le navigateur demande une signature au backend (la clé secrète ne quitte jamais le serveur) ;
 *  2. il envoie la photo / vidéo directement à Cloudinary (pas de gros fichier sur Render) ;
 *  3. il transmet ensuite l'URL obtenue au backend, qui vérifie qu'elle vient bien de notre compte.
 */
@Service
public class CloudinaryService {

    @Value("${app.cloudinary.cloud-name:}")
    private String cloudName;

    @Value("${app.cloudinary.api-key:}")
    private String apiKey;

    @Value("${app.cloudinary.api-secret:}")
    private String apiSecret;

    @Value("${app.cloudinary.folder:courvoiturage/messages}")
    private String dossier;

    public boolean estConfigure() {
        return !cloudName.isBlank() && !apiKey.isBlank() && !apiSecret.isBlank();
    }

    public Map<String, Object> genererSignatureUpload() {
        if (!estConfigure()) {
            throw new IllegalStateException("Cloudinary n'est pas configuré sur le serveur.");
        }
        long timestamp = System.currentTimeMillis() / 1000;

        // Paramètres signés, triés par ordre alphabétique, puis la clé secrète collée à la fin
        String aSigner = "folder=" + dossier + "&timestamp=" + timestamp + apiSecret;

        Map<String, Object> reponse = new LinkedHashMap<>();
        reponse.put("cloudName", cloudName);
        reponse.put("apiKey", apiKey);
        reponse.put("timestamp", timestamp);
        reponse.put("folder", dossier);
        reponse.put("signature", sha1Hex(aSigner));
        reponse.put("uploadUrl", "https://api.cloudinary.com/v1_1/" + cloudName + "/auto/upload");
        return reponse;
    }

    /** Refuse toute URL qui ne vient pas de notre compte Cloudinary. */
    public void verifierUrl(String url) {
        if (!estConfigure()) {
            throw new IllegalStateException("Cloudinary n'est pas configuré sur le serveur.");
        }
        String prefixe = "https://res.cloudinary.com/" + cloudName + "/";
        if (url == null || !url.startsWith(prefixe) || url.length() > 1000) {
            throw new IllegalArgumentException("URL de média invalide.");
        }
    }

    private static String sha1Hex(String texte) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            return HexFormat.of().formatHex(md.digest(texte.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-1 indisponible", e);
        }
    }
}
