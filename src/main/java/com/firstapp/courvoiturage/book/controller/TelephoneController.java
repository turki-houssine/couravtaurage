package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.entity.Utilisateur;
import com.firstapp.courvoiturage.book.repository.UtilisateurRepository;
import com.firstapp.courvoiturage.book.service.SmsService;
import com.firstapp.courvoiturage.book.service.UtilisateurCourantService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 📱 Vérification du numéro de téléphone par code SMS (inactive sans fournisseur SMS). */
@RestController
@RequestMapping("/api/telephone")
@RequiredArgsConstructor
public class TelephoneController {

    private static final long VALIDITE_MS = 10 * 60 * 1000;
    private static final long DELAI_RENVOI_MS = 60 * 1000;
    private static final int ESSAIS_MAX = 5;

    private final SmsService smsService;
    private final UtilisateurCourantService utilisateurCourant;
    private final UtilisateurRepository utilisateurRepository;
    private final SecureRandom aleatoire = new SecureRandom();

    private record CodeEnAttente(String numero, String code, long creeLe, int essais) {}

    private final Map<Long, CodeEnAttente> codes = new ConcurrentHashMap<>();

    @GetMapping("/statut")
    public Map<String, Object> statut() {
        Utilisateur moi = utilisateurCourant.get();
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("actif", smsService.actif());
        r.put("telephone", moi.getTelephone());
        r.put("verifie", estVerifie(moi));
        return r;
    }

    @PostMapping("/envoyer-code")
    public ResponseEntity<Map<String, Object>> envoyerCode() {
        Utilisateur moi = utilisateurCourant.get();
        if (!smsService.actif()) return erreur("La vérification par SMS n'est pas encore disponible.");
        String numero = SmsService.normaliser(moi.getTelephone());
        if (numero == null || numero.length() < 9) return erreur("Ajoute d'abord ton numéro de téléphone dans ton profil.");
        if (estVerifie(moi)) return erreur("Ton numéro est déjà vérifié.");
        CodeEnAttente precedent = codes.get(moi.getId());
        if (precedent != null && System.currentTimeMillis() - precedent.creeLe() < DELAI_RENVOI_MS) {
            return erreur("Attends une minute avant de demander un nouveau code.");
        }
        String code = String.format("%06d", aleatoire.nextInt(1_000_000));
        try {
            smsService.envoyer(numero, "Courvoiturage : ton code de vérification est " + code + ". Il expire dans 10 minutes.");
        } catch (IllegalStateException e) {
            return erreur(e.getMessage());
        }
        codes.put(moi.getId(), new CodeEnAttente(numero, code, System.currentTimeMillis(), 0));
        return ResponseEntity.ok(Map.of("message", "Code envoyé au " + masquer(numero) + "."));
    }

    @PostMapping("/verifier")
    public ResponseEntity<Map<String, Object>> verifier(@RequestBody Map<String, String> corps) {
        Utilisateur moi = utilisateurCourant.get();
        CodeEnAttente attente = codes.get(moi.getId());
        if (attente == null || System.currentTimeMillis() - attente.creeLe() > VALIDITE_MS) {
            codes.remove(moi.getId());
            return erreur("Code expiré. Demande un nouveau code.");
        }
        if (!attente.numero().equals(SmsService.normaliser(moi.getTelephone()))) {
            codes.remove(moi.getId());
            return erreur("Ton numéro a changé. Demande un nouveau code.");
        }
        String saisi = corps.getOrDefault("code", "").replaceAll("\\s", "");
        if (!attente.code().equals(saisi)) {
            int essais = attente.essais() + 1;
            if (essais >= ESSAIS_MAX) {
                codes.remove(moi.getId());
                return erreur("Trop d'essais. Demande un nouveau code.");
            }
            codes.put(moi.getId(), new CodeEnAttente(attente.numero(), attente.code(), attente.creeLe(), essais));
            return erreur("Code incorrect.");
        }
        codes.remove(moi.getId());
        moi.setTelephoneVerifie(attente.numero());
        utilisateurRepository.save(moi);
        return ResponseEntity.ok(Map.of("message", "✅ Numéro vérifié !"));
    }

    private static boolean estVerifie(Utilisateur u) {
        return u.getTelephoneVerifie() != null && u.getTelephoneVerifie().equals(SmsService.normaliser(u.getTelephone()));
    }

    private static String masquer(String numero) {
        return numero.length() <= 4 ? numero : "•••• " + numero.substring(numero.length() - 3);
    }

    private static ResponseEntity<Map<String, Object>> erreur(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
}
