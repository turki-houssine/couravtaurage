package com.firstapp.courvoiturage.book.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Point d'envoi UNIQUE de tous les emails de l'application.
 *
 * - app.mail.provider=smtp  (développement) : Gmail SMTP via JavaMailSender, comme avant.
 * - app.mail.provider=brevo (production)    : API HTTP de Brevo.
 *
 * Pourquoi Brevo en production ? Render (offre gratuite) bloque les ports SMTP 25/465/587 :
 * Gmail SMTP y est impossible. L'API HTTP de Brevo passe par le port 443 (HTTPS), qui n'est pas bloqué.
 */
@Service
public class MailSenderService {

    private static final Logger log = LoggerFactory.getLogger(MailSenderService.class);
    private static final String BREVO_URL = "https://api.brevo.com/v3/smtp/email";

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Value("${app.mail.provider:smtp}")
    private String provider;

    @Value("${app.mail.brevo-api-key:}")
    private String brevoApiKey;

    // Adresse d'expédition. En production avec Brevo, elle doit être VÉRIFIÉE dans Brevo (Senders).
    @Value("${app.mail.from:${spring.mail.username:}}")
    private String expediteur;

    @Value("${app.mail.from-name:Covoiturage}")
    private String nomExpediteur;

    public MailSenderService(ObjectProvider<JavaMailSender> mailSenderProvider, ObjectMapper objectMapper) {
        this.mailSenderProvider = mailSenderProvider;
        this.objectMapper = objectMapper;
    }

    public String getExpediteur() {
        return expediteur;
    }

    /** Email en texte brut. Lève une RuntimeException si l'envoi échoue. */
    public void envoyerTexte(String destinataire, String sujet, String texte) {
        if (modeBrevo()) {
            envoyerViaBrevo(destinataire, sujet, texte, false);
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        if (expediteur != null && !expediteur.isBlank()) {
            message.setFrom(expediteur);
        }
        message.setTo(destinataire);
        message.setSubject(sujet);
        message.setText(texte);
        smtp().send(message);
    }

    /** Email HTML. Lève une RuntimeException si l'envoi échoue. */
    public void envoyerHtml(String destinataire, String sujet, String html) {
        if (modeBrevo()) {
            envoyerViaBrevo(destinataire, sujet, html, true);
            return;
        }
        try {
            JavaMailSender mailSender = smtp();
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            if (expediteur != null && !expediteur.isBlank()) {
                helper.setFrom(expediteur);
            }
            helper.setTo(destinataire);
            helper.setSubject(sujet);
            helper.setText(html, true);
            mailSender.send(message);
        } catch (jakarta.mail.MessagingException e) {
            throw new RuntimeException("Erreur lors de la préparation de l'email.", e);
        }
    }

    // ------------------------------------------------------------------ privé

    private boolean modeBrevo() {
        return "brevo".equalsIgnoreCase(provider);
    }

    private JavaMailSender smtp() {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            throw new IllegalStateException(
                    "Aucun serveur SMTP configuré (spring.mail.host) et app.mail.provider n'est pas 'brevo'.");
        }
        return mailSender;
    }

    private void envoyerViaBrevo(String destinataire, String sujet, String contenu, boolean html) {
        if (brevoApiKey == null || brevoApiKey.isBlank()) {
            throw new IllegalStateException("BREVO_API_KEY n'est pas défini.");
        }
        if (expediteur == null || expediteur.isBlank()) {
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
}
