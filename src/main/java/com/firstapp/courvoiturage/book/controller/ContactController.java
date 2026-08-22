package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.entity.Contact;
import com.firstapp.courvoiturage.book.entity.ContactInfoResponse;
import com.firstapp.courvoiturage.book.entity.ContactRequest;
import com.firstapp.courvoiturage.book.service.ContactService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/contact")
public class ContactController {

    private final ContactService contactService;

    public ContactController(ContactService contactService) {
        this.contactService = contactService;
    }

    // 👉 POST /api/contact — envoi du formulaire (bouton "Envoyer le message")
    // 🔒 Nécessite un JWT valide.
    // IMPORTANT : cette vérification en contrôleur est une défense en profondeur.
    // La protection principale doit venir de SecurityConfig :
    //   .requestMatchers(HttpMethod.POST, "/api/contact").authenticated()
    // Sans ça, un visiteur non connecté passe quand même ce endpoint car Spring
    // Security attache un AnonymousAuthenticationToken aux requêtes non authentifiées,
    // et authentication.isAuthenticated() renvoie true sur ce token (comportement
    // normal de Spring) — d'où le test explicite instanceof AnonymousAuthenticationToken.
    @PostMapping
    public ResponseEntity<?> envoyerMessage(@Valid @RequestBody ContactRequest req, Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "message", "Vous devez être connecté pour envoyer un message."
            ));
        }

        // 👇 On ignore l'email éventuellement fourni dans le body et on utilise celui
        // du compte authentifié (le JWT porte l'email comme "subject" dans cette app,
        // cf. Service.login / user_dataill côté frontend). Ça évite qu'un utilisateur
        // connecté usurpe l'adresse d'un tiers via le formulaire.
        // ⚠️ Si ton JWT porte plutôt un userId, adapte cette ligne en conséquence.
        req.setEmail(authentication.getName());

        Contact saved = contactService.traiterNouveauMessage(req);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "Votre message a bien été envoyé. Nous vous répondrons sous 24h.",
                "id", saved.getId()
        ));
    }

    // 👉 GET /api/contact/coordonnees — bloc "Nos coordonnées" + "Assistance trajets"
    // 🌐 PUBLIC — aucune donnée sensible, pas besoin de JWT
    @GetMapping("/coordonnees")
    public ResponseEntity<ContactInfoResponse> getCoordonnees() {
        ContactInfoResponse infos = new ContactInfoResponse(
                "Mrezga, Nabeul",
                "houssineturki45@gmail.com",
                "+216 54 490 351",
                "Lun — Sam · 8h00 à 19h00",
                "+216 54 490 351",
                true
        );
        return ResponseEntity.ok(infos);
    }
}