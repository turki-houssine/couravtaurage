package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.entity.Contact;
import com.firstapp.courvoiturage.book.entity.ContactRequest;
import com.firstapp.courvoiturage.book.repository.ContactRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class ContactService {

    private final ContactRepository contactRepository;
    private final ContactMailService contactMailService;

    public ContactService(ContactRepository contactRepository, ContactMailService contactMailService) {
        this.contactRepository = contactRepository;
        this.contactMailService = contactMailService;
    }

    /**
     * Enregistre le message en base puis déclenche les emails (async, ne bloque pas la réponse HTTP)
     */
    public Contact traiterNouveauMessage(ContactRequest req) {
        Contact contact = new Contact();
        contact.setPrenom(trimOuNull(req.getPrenom()));
        contact.setNom(trimOuNull(req.getNom()));
        contact.setEmail(trimOuNull(req.getEmail()));
        contact.setTelephone(trimOuNull(req.getTelephone()));
        contact.setSujet(req.getSujet());
        contact.setMessage(trimOuNull(req.getMessage()));

        Contact saved = contactRepository.save(contact);

        // 👇 délégué à un bean séparé pour que le proxy @Async de Spring s'applique réellement
        // (voir le commentaire dans ContactMailService à propos de l'auto-invocation)
        contactMailService.envoyerNotificationSupport(saved);
        contactMailService.envoyerConfirmationUtilisateur(saved);

        return saved;
    }

    private String trimOuNull(String valeur) {
        return StringUtils.hasText(valeur) ? valeur.trim() : null;
    }
}