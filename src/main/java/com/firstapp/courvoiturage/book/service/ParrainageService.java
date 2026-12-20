package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.entity.Utilisateur;
import com.firstapp.courvoiturage.book.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** 🎁 Parrainage : chaque utilisateur a un code personnel à partager. */
@Service
@RequiredArgsConstructor
public class ParrainageService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // sans 0/O ni 1/I
    private final SecureRandom aleatoire = new SecureRandom();
    private final UtilisateurRepository utilisateurRepository;

    @Value("${app.frontend.url:https://courvoiturage.vercel.app}")
    private String frontendUrl;

    @Transactional
    public Map<String, Object> monParrainage(Utilisateur moi) {
        Utilisateur u = utilisateurRepository.findById(moi.getId()).orElseThrow();
        if (u.getCodeParrainage() == null) {
            u.setCodeParrainage(nouveauCode(u.getPrenom()));
            utilisateurRepository.save(u);
        }
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("code", u.getCodeParrainage());
        r.put("lien", frontendUrl.replaceAll("/+$", "") + "/register?parrain=" + u.getCodeParrainage());
        r.put("filleuls", u.getNombreFilleuls() == null ? 0 : u.getNombreFilleuls());
        return r;
    }

    /** Ex. : HOUSS-7K3P (début du prénom + 4 caractères aléatoires), unique. */
    private String nouveauCode(String prenom) {
        String base = prenom == null ? "" : Normalizer.normalize(prenom, Normalizer.Form.NFD)
                .replaceAll("[^A-Za-z]", "").toUpperCase(Locale.ROOT);
        base = base.length() > 5 ? base.substring(0, 5) : base;
        if (base.isEmpty()) base = "CV";
        for (int essai = 0; essai < 20; essai++) {
            StringBuilder sb = new StringBuilder(base).append('-');
            for (int i = 0; i < 4; i++) sb.append(ALPHABET.charAt(aleatoire.nextInt(ALPHABET.length())));
            String code = sb.toString();
            if (utilisateurRepository.findByCodeParrainage(code).isEmpty()) return code;
        }
        throw new IllegalStateException("Impossible de générer un code de parrainage.");
    }
}
