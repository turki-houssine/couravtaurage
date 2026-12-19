package com.firstapp.courvoiturage.book.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Point d'envoi UNIQUE de tous les emails de l'application.
 *
 * app.mail.provider :
 *  - smtp      (développement) : Gmail SMTP via JavaMailSender, comme avant.
 *  - gmail-api (production)    : API Gmail en HTTPS, envoyé depuis TON compte Gmail.
 *  - brevo     (optionnel)     : API HTTP de Brevo.
 *
 * Pourquoi une API HTTP en production ? Render (offre gratuite) bloque les ports SMTP 25/465/587.
 * Les API Gmail et Brevo passent par le port 443 (HTTPS), qui n'est pas bloqué.
 */
@Service
public class MailSenderService {

    private static final Logger log = LoggerFactory.getLogger(MailSenderService.class);
    private static final String BREVO_URL = "https://api.brevo.com/v3/smtp/email";
    private static final String GOOGLE_TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String GMAIL_SEND_URL = "https://gmail.googleapis.com/gmail/v1/users/me/messages/send";

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Value("${app.mail.provider:smtp}")
    private String provider;

    // ---- Brevo
    @Value("${app.mail.brevo-api-key:}")
    private String brevoApiKey;

    // ---- API Gmail (OAuth2)
    @Value("${app.mail.gmail.client-id:}")
    private String gmailClientId;

    @Value("${app.mail.gmail.client-secret:}")
    private String gmailClientSecret;

    @Value("${app.mail.gmail.refresh-token:}")
    private String gmailRefreshToken;

    // Adresse d'expédition (avec l'API Gmail : l'adresse du compte Gmail autorisé)
    @Value("${app.mail.from:${spring.mail.username:}}")
    private String expediteur;

    @Value("${app.mail.from-name:Covoiturage}")
    private String nomExpediteur;

    // Cache du jeton d'accès Google (valable ~1 h)
    private String gmailAccessToken;
    private Instant gmailAccessTokenExpiration = Instant.EPOCH;

    public MailSenderService(ObjectProvider<JavaMailSender> mailSenderProvider, ObjectMapper objectMapper) {
        this.mailSenderProvider = mailSenderProvider;
        this.objectMapper = objectMapper;
    }

    public String getExpediteur() {
        return expediteur;
    }

    /** Email en texte brut. Lève une RuntimeException si l'envoi échoue. */
    public void envoyerTexte(String destinataire, String sujet, String texte) {
        envoyer(destinataire, sujet, texte, false);
    }

    /** Email HTML. Lève une RuntimeException si l'envoi échoue. */
    public void envoyerHtml(String destinataire, String sujet, String html) {
        envoyer(destinataire, sujet, html, true);
    }

    private void envoyer(String destinataire, String sujet, String contenu, boolean html) {
        switch (provider == null ? "smtp" : provider.trim().toLowerCase()) {
            case "gmail-api" -> envoyerViaGmailApi(destinataire, sujet, contenu, html);
            case "brevo" -> envoyerViaBrevo(destinataire, sujet, contenu, html);
            default -> envoyerViaSmtp(destinataire, sujet, contenu, html);
        }
    }

    // ================================================================== SMTP (local)

    private void envoyerViaSmtp(String destinataire, String sujet, String contenu, boolean html) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            throw new IllegalStateException(
                    "Aucun serveur SMTP configuré (spring.mail.host) et app.mail.provider vaut 'smtp'.");
        }

        if (!html) {
            SimpleMailMessage message = new SimpleMailMessage();
            if (expediteur != null && !expediteur.isBlank()) {
                message.setFrom(expediteur);
            }
            message.setTo(destinataire);
            message.setSubject(sujet);
            message.setText(contenu);
            mailSender.send(message);
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            if (expediteur != null && !expediteur.isBlank()) {
                helper.setFrom(expediteur);
            }
            helper.setTo(destinataire);
            helper.setSubject(sujet);
            helper.setText(contenu, true);
            mailSender.send(message);
        } catch (jakarta.mail.MessagingException e) {
            throw new RuntimeException("Erreur lors de la préparation de l'email.", e);
        }
    }

    // ================================================================== API Gmail (production)

    private void envoyerViaGmailApi(String destinataire, String sujet, String contenu, boolean html) {
        try {
            // 1. Construire l'email au format standard (RFC 822)
            MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
            if (expediteur != null && !expediteur.isBlank()) {
                message.setFrom(new InternetAddress(expediteur, nomExpediteur, StandardCharsets.UTF_8.name()));
            }
            message.addRecipient(jakarta.mail.Message.RecipientType.TO, new InternetAddress(destinataire));
            message.setSubject(sujet, StandardCharsets.UTF_8.name());
            if (html) {
                message.setText(contenu, StandardCharsets.UTF_8.name(), "html");
            } else {
                message.setText(contenu, StandardCharsets.UTF_8.name());
            }

            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            message.writeTo(buffer);
            String raw = Base64.getUrlEncoder().encodeToString(buffer.toByteArray());

            // 2. L'envoyer via l'API Gmail
            String json = objectMapper.writeValueAsString(Map.of("raw", raw));
            HttpRequest requete = HttpRequest.newBuilder()
                    .uri(URI.create(GMAIL_SEND_URL))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + jetonGmail())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> reponse = httpClient.send(requete, HttpResponse.BodyHandlers.ofString());
            if (reponse.statusCode() == 401) {
                gmailAccessTokenExpiration = Instant.EPOCH; // jeton expiré : on forcera un nouveau au prochain envoi
            }
            if (reponse.statusCode() < 200 || reponse.statusCode() >= 300) {
                throw new RuntimeException("L'API Gmail a refusé l'email (HTTP " + reponse.statusCode() + ") : " + reponse.body());
            }
            log.info("📧 Email envoyé via l'API Gmail à {} — {}", destinataire, sujet);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Envoi de l'email interrompu.", e);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de l'envoi de l'email via l'API Gmail.", e);
        }
    }

    /** Renvoie un jeton d'accès Google valide (rafraîchi automatiquement grâce au refresh token). */
    private synchronized String jetonGmail() throws Exception {
        if (gmailAccessToken != null && Instant.now().isBefore(gmailAccessTokenExpiration)) {
            return gmailAccessToken;
        }
        if (vide(gmailClientId) || vide(gmailClientSecret) || vide(gmailRefreshToken)) {
            throw new IllegalStateException(
                    "API Gmail non configurée : définissez GMAIL_CLIENT_ID, GMAIL_CLIENT_SECRET et GMAIL_REFRESH_TOKEN.");
        }

        String corps = "client_id=" + enc(gmailClientId)
                + "&client_secret=" + enc(gmailClientSecret)
                + "&refresh_token=" + enc(gmailRefreshToken)
                + "&grant_type=refresh_token";

        HttpRequest requete = HttpRequest.newBuilder()
                .uri(URI.create(GOOGLE_TOKEN_URL))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(corps))
                .build();

        HttpResponse<String> reponse = httpClient.send(requete, HttpResponse.BodyHandlers.ofString());
        if (reponse.statusCode() != 200) {
            throw new IllegalStateException("Impossible d'obtenir un jeton Google (HTTP " + reponse.statusCode() + ") : " + reponse.body());
        }

        JsonNode noeud = objectMapper.readTree(reponse.body());
        gmailAccessToken = noeud.path("access_token").asText();
        long expireDans = noeud.path("expires_in").asLong(3600);
        gmailAccessTokenExpiration = Instant.now().plusSeconds(Math.max(60, expireDans - 60));
        return gmailAccessToken;
    }

    // ================================================================== Brevo (optionnel)

    private void envoyerViaBrevo(String destinataire, String sujet, String contenu, boolean html) {
        if (vide(brevoApiKey)) {
            throw new IllegalStateException("BREVO_API_KEY n'est pas défini.");
        }
        if (vide(expediteur)) {
            throw new IllegalStateException("MAIL_FROM n'est pas défini (adresse d'expédition vérifiée dans Brevo).");
        }

        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("sender", Map.of("name", nomExpediteur, "email", expediteur));
        corps.put("to", List.of(Map.of("email", destinataire)));
        corps.put("subject", sujet);
        corps.put(html ? "htmlContent" : "textContent", contenu);

        try {
            String json = objectMapper.writeValueAsString(corps);

            HttpRequest requete = HttpRequest.newBuilder()
                    .uri(URI.create(BREVO_URL))
                    .timeout(Duration.ofSeconds(20))
                    .header("api-key", brevoApiKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> reponse = httpClient.send(requete, HttpResponse.BodyHandlers.ofString());
            if (reponse.statusCode() < 200 || reponse.statusCode() >= 300) {
                throw new RuntimeException("Brevo a refusé l'email (HTTP " + reponse.statusCode() + ") : " + reponse.body());
            }
            log.info("📧 Email envoyé via Brevo à {} — {}", destinataire, sujet);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Envoi de l'email interrompu.", e);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de l'envoi de l'email via Brevo.", e);
        }
    }

    // ================================================================== utilitaires

    private static boolean vide(String s) {
        return s == null || s.isBlank();
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
