package com.firstapp.courvoiturage.book.service;

import jakarta.mail.MessagingException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private final MailSenderService mailSenderService;

    // URL du frontend Angular (liens dans les emails).
    // Local : http://localhost:4200 — Production : FRONTEND_URL (ex. https://courvoiturage.vercel.app)
    @Value("${app.frontend.url:http://localhost:4200}")
    private String frontendUrl;

    public EmailService(MailSenderService mailSenderService) {
        this.mailSenderService = mailSenderService;
    }

    public void envoyerEmailVerification(String destinataire, String token) {
        mailSenderService.envoyerTexte(
                destinataire,
                "✅ Vérifiez votre compte Covoiturage",
                "Bonjour,\n\n" +
                        "Merci de vous être inscrit sur notre plateforme de covoiturage !\n\n" +
                        "Cliquez sur le lien ci-dessous pour vérifier votre email :\n\n" +
                        frontend() + "/verify?token=" + token + "\n\n" +
                        "Ce lien expire dans 24 heures.\n\n" +
                        "Si vous n'avez pas créé de compte, ignorez cet email.\n\n" +
                        "L'équipe Covoiturage"
        );
    }

    @Async
    public void envoyerEmailResetPassword(String email, String token) throws MessagingException {
        String lien = frontend() + "/reinitialiser-mot-de-passe?token=" + token;

        mailSenderService.envoyerHtml(
                email,
                "Réinitialisation de votre mot de passe",
                "<p>Bonjour,</p>" +
                        "<p>Vous avez demandé la réinitialisation de votre mot de passe.</p>" +
                        "<p><a href='" + lien + "'>Cliquez ici pour réinitialiser votre mot de passe</a> (valide 15 minutes)</p>" +
                        "<p>Si vous n'êtes pas à l'origine de cette demande, ignorez cet email.</p>"
        );
    }

    private String frontend() {
        return frontendUrl.endsWith("/") ? frontendUrl.substring(0, frontendUrl.length() - 1) : frontendUrl;
    }
}
