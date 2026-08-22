package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.entity.Contact;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Service dédié à l'envoi des emails liés au contact.
 *
 * 👇 IMPORTANT : ce code est volontairement séparé de ContactService.
 * Si les méthodes @Async restent dans ContactService et sont appelées via
 * this.methode(...) depuis traiterNouveauMessage(...), Spring NE PASSE PAS
 * par le proxy AOP (auto-invocation) : les méthodes s'exécutent alors de
 * façon SYNCHRONE, ce qui annule tout l'intérêt de @Async et bloque la
 * réponse HTTP le temps d'envoyer les 2 emails.
 * En injectant ce service depuis ContactService, l'appel passe bien par
 * le proxy Spring et l'exécution est réellement asynchrone.
 */
@Service
public class ContactMailService {

    private static final Logger log = LoggerFactory.getLogger(ContactMailService.class);

    private final JavaMailSender mailSender;

    @Value("${contact.support-email:houssineturki45@gmail.com}")
    private String emailSupport;

    // 👇 adresse d'expédition — doit correspondre (ou être cohérente) au compte
    // authentifié auprès du serveur SMTP (spring.mail.username dans application.properties)
    @Value("${spring.mail.username}")
    private String emailExpediteur;

    public ContactMailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Async
    public void envoyerNotificationSupport(Contact contact) {
        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setFrom(emailExpediteur);
        mail.setTo(emailSupport);
        mail.setSubject("📩 Nouveau message de contact — " + contact.getSujet());
        mail.setText(
                "Nouveau message reçu via le formulaire de contact :\n\n" +
                        "Nom : " + contact.getPrenom() + " " + contact.getNom() + "\n" +
                        "Email : " + contact.getEmail() + "\n" +
                        "Téléphone : " + (contact.getTelephone() != null ? contact.getTelephone() : "-") + "\n" +
                        "Sujet : " + contact.getSujet() + "\n\n" +
                        "Message :\n" + contact.getMessage() + "\n\n" +
                        "Reçu le : " + contact.getDateEnvoi()
        );
        try {
            mailSender.send(mail);
        } catch (Exception e) {
            log.error("❌ Échec envoi email notification support (contact id={})", contact.getId(), e);
        }
    }

    @Async
    public void envoyerConfirmationUtilisateur(Contact contact) {
        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setFrom(emailExpediteur);
        mail.setTo(contact.getEmail());
        mail.setSubject("Nous avons bien reçu votre message — Covoiturage");
        mail.setText(
                "Bonjour " + contact.getPrenom() + ",\n\n" +
                        "Merci de nous avoir contactés. Nous avons bien reçu votre message concernant : " +
                        contact.getSujet() + ".\n" +
                        "Notre équipe vous répondra dans les plus brefs délais (sous 24h).\n\n" +
                        "Récapitulatif de votre message :\n\"" + contact.getMessage() + "\"\n\n" +
                        "À bientôt,\nL'équipe Covoiturage"
        );
        try {
            mailSender.send(mail);
        } catch (Exception e) {
            log.error("❌ Échec envoi email confirmation utilisateur (contact id={})", contact.getId(), e);
        }
    }
}