package com.firstapp.courvoiturage.book.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

/**
 * 📱 Envoi de SMS (vérification du numéro de téléphone).
 *
 * Désactivé tant que les variables d'environnement ne sont pas définies sur Render :
 *   SMS_PROVIDER=twilio
 *   TWILIO_ACCOUNT_SID=...
 *   TWILIO_AUTH_TOKEN=...
 *   TWILIO_FROM=+1...        (numéro ou nom d'expéditeur fourni par Twilio)
 * Aucune clé n'est écrite dans le code ni dans GitHub.
 */
@Slf4j
@Service
public class SmsService {

    private final String fournisseur;
    private final String accountSid;
    private final String authToken;
    private final String expediteur;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public SmsService(@Value("${SMS_PROVIDER:}") String fournisseur,
                      @Value("${TWILIO_ACCOUNT_SID:}") String accountSid,
                      @Value("${TWILIO_AUTH_TOKEN:}") String authToken,
                      @Value("${TWILIO_FROM:}") String expediteur) {
        this.fournisseur = fournisseur == null ? "" : fournisseur.trim().toLowerCase();
        this.accountSid = accountSid;
        this.authToken = authToken;
        this.expediteur = expediteur;
    }

    /** Vrai seulement quand un fournisseur SMS est configuré. */
    public boolean actif() {
        return "twilio".equals(fournisseur)
                && !accountSid.isBlank() && !authToken.isBlank() && !expediteur.isBlank();
    }

    /** « 22 123 456 » / « 0021622123456 » / « +216 22123456 » → « +21622123456 ». */
    public static String normaliser(String telephone) {
        if (telephone == null) return null;
        String chiffres = telephone.replaceAll("[^0-9+]", "");
        if (chiffres.startsWith("00")) chiffres = "+" + chiffres.substring(2);
        if (chiffres.matches("\\d{8}")) chiffres = "+216" + chiffres;
        if (!chiffres.startsWith("+") && chiffres.startsWith("216") && chiffres.length() == 11) chiffres = "+" + chiffres;
        return chiffres;
    }

    public void envoyer(String telephone, String texte) {
        if (!actif()) throw new IllegalStateException("L'envoi de SMS n'est pas encore activé.");
        String corps = "To=" + URLEncoder.encode(normaliser(telephone), StandardCharsets.UTF_8)
                + "&From=" + URLEncoder.encode(expediteur, StandardCharsets.UTF_8)
                + "&Body=" + URLEncoder.encode(texte, StandardCharsets.UTF_8);
        String auth = Base64.getEncoder().encodeToString((accountSid + ":" + authToken).getBytes(StandardCharsets.UTF_8));
        HttpRequest requete = HttpRequest.newBuilder()
                .uri(URI.create("https://api.twilio.com/2010-04-01/Accounts/" + accountSid + "/Messages.json"))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Basic " + auth)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(corps))
                .build();
        try {
            HttpResponse<String> reponse = http.send(requete, HttpResponse.BodyHandlers.ofString());
            if (reponse.statusCode() >= 300) {
                log.warn("[SMS] refus du fournisseur ({}) : {}", reponse.statusCode(), reponse.body());
                throw new IllegalStateException("Le SMS n'a pas pu être envoyé. Vérifie ton numéro.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Le SMS n'a pas pu être envoyé.");
        } catch (java.io.IOException e) {
            log.warn("[SMS] erreur réseau : {}", e.getMessage());
            throw new IllegalStateException("Le SMS n'a pas pu être envoyé.");
        }
    }
}
