package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.entity.Contact;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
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

    // 👇 Envoi via MailSenderService : Gmail SMTP en local, API Brevo en production
    private final MailSenderService mailSenderService;

    @Value("${contact.support-email:houssineturki45@gmail.com}")
    private String emailSupport;

    public ContactMailService(MailSenderService mailSenderService) {
        this.mailSenderService = mailSenderService;
    }

    @Async
    public void envoyerNotificationSupport(Contact contact) {
        String sujet = "📩 Nouveau message de contact — " + contact.getSujet();
        String texte = (
                "Nouveau message reçu via le formulaire de contact :\n\n" +
                        "Nom : " + contact.getPrenom() + " " + contact.getNom() + "\n" +
                        "Email : " + contact.getEmail() + "\n" +
                        "Téléphone : " + (contact.getTelephone() != null ? contact.getTelephone() : "-") + "\n" +
                        "Sujet : " + contact.getSujet() + "\n\n" +
                        "Message :\n" + contact.getMessage() + "\n\n" +
                        "Reçu le : " + contact.getDateEnvoi()
        );
        try {
            mailSenderService.envoyerTexte(emailSupport, sujet, texte);
        } catch (Exception e) {
            log.error("❌ Échec envoi email notification support (contact id={})", contact.getId(), e);
        }
    }

    @Async
    public void envoyerConfirmationUtilisateur(Contact contact) {
        String sujet = "Nous avons bien reçu votre message — Covoiturage";
        String texte = (
                "Bonjour " + contact.getPrenom() + ",\n\n" +
                        "Merci de nous avoir contactés. Nous avons bien reçu votre message concernant : " +
                        contact.getSujet() + ".\n" +
                        "Notre équipe vous répondra dans les plus brefs délais (sous 24h).\n\n" +
                        "Récapitulatif de votre message :\n\"" + contact.getMessage() + "\"\n\n" +
                        "À bientôt,\nL'équipe Covoiturage"
        );
        try {
            mailSenderService.envoyerTexte(contact.getEmail(), sujet, texte);
        } catch (Exception e) {
            log.error("❌ Échec envoi email confirmation utilisateur (contact id={})", contact.getId(), e);
        }
    }
}