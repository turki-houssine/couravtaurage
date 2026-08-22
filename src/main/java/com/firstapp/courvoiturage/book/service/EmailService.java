package com.firstapp.courvoiturage.book.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    public void envoyerEmailVerification(String destinataire, String token) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(destinataire);
        message.setSubject("✅ Vérifiez votre compte Covoiturage");
        message.setText(
                "Bonjour,\n\n" +
                        "Merci de vous être inscrit sur notre plateforme de covoiturage !\n\n" +
                        "Cliquez sur le lien ci-dessous pour vérifier votre email :\n\n" +
                        "http://localhost:4200/verify?token=" + token + "\n\n" +
                        "Ce lien expire dans 24 heures.\n\n" +
                        "Si vous n'avez pas créé de compte, ignorez cet email.\n\n" +
                        "L'équipe Covoiturage"
        );
        mailSender.send(message);

    }
    @Async
    public void envoyerEmailResetPassword(String email, String token) throws MessagingException {
        String lien = "http://localhost:4200/reinitialiser-mot-de-passe?token=" + token;

        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true);

        helper.setTo(email);
        helper.setSubject("Réinitialisation de votre mot de passe");
        helper.setText(
                "<p>Bonjour,</p>" +
                        "<p>Vous avez demandé la réinitialisation de votre mot de passe.</p>" +
                        "<p><a href='" + lien + "'>Cliquez ici pour réinitialiser votre mot de passe</a> (valide 15 minutes)</p>" +
                        "<p>Si vous n'êtes pas à l'origine de cette demande, ignorez cet email.</p>",
                true
        );

        mailSender.send(message);
    }
}