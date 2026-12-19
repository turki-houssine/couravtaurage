package com.firstapp.courvoiturage.book.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AiLocationService {

    private final RestTemplate restTemplate;

    // 👇 Liste de clés API Gemini, séparées par des virgules dans application.properties.
    // Ex: gemini.api.keys=cle1,cle2,cle3,cle4
    // On essaie les clés dans l'ordre ; dès qu'une clé fonctionne, on l'utilise.
    // Si une clé renvoie 429 (quota dépassé), on passe automatiquement à la suivante.
    @Value("#{'${gemini.api.keys:}'.split(',')}")
    private List<String> apiKeys;

    // 👇 Modèle configurable (même modèle que Rafik par défaut : gemini.model).
    // Avant : "gemini-3.5-flash" écrit en dur, différent de la config -> réponses très lentes.
    @Value("${gemini.location-model:${gemini.model:gemini-3.6-flash}}")
    private String modele;

    private String baseUrl() {
        return "https://generativelanguage.googleapis.com/v1beta/models/" + modele.trim() + ":generateContent";
    }

    private static final String SYSTEM_PROMPT_DOUBLE = """
    Tu es un assistant qui convertit deux descriptions en langage naturel de lieux en Tunisie
    en requêtes de recherche géographique précises, utilisables par un service de géocodage.
    Réponds UNIQUEMENT au format suivant, sur deux lignes, sans phrase, sans guillemets :
    DEPART: <lieu normalisé ville + lieu si possible, Tunisie>
    ARRIVEE: <lieu normalisé ville + lieu si possible, Tunisie>
    Si un lieu est trop vague ou introuvable, mets INCONNU à sa place (garde le format 2 lignes).
    Exemple :
    DEPART: ISET Kélibia, Tunisie
    ARRIVEE: Plage Nabeul, Tunisie
    """;

    // 👇 Prompt dédié à l'interprétation d'un seul lieu (utilisé par interpreterLieu).
    private static final String SYSTEM_PROMPT_SIMPLE = """
    Tu es un assistant qui convertit une description en langage naturel d'un lieu en Tunisie
    en requête de recherche géographique précise, utilisable par un service de géocodage.
    Réponds UNIQUEMENT avec le lieu normalisé (ville + lieu si possible, Tunisie),
    sans phrase, sans guillemets, sur une seule ligne.
    Si le lieu est trop vague ou introuvable, réponds uniquement : INCONNU
    Exemple :
    ISET Kélibia, Tunisie
    """;

    public String[] interpreterLieuxDepartArrivee(String texteDepart, String texteArrivee) {
        String texteCombine = "Départ: " + texteDepart + "\nArrivée: " + texteArrivee;
        String texte = appellerGeminiAvecFallbackDeCle(SYSTEM_PROMPT_DOUBLE, texteCombine, 2);
        return parserReponseDoubleLigne(texte.trim());
    }

    private String[] parserReponseDoubleLigne(String texte) {
        String[] lignes = texte.split("\n");
        String depart = "INCONNU";
        String arrivee = "INCONNU";

        for (String ligne : lignes) {
            if (ligne.startsWith("DEPART:")) {
                depart = ligne.substring("DEPART:".length()).trim();
            } else if (ligne.startsWith("ARRIVEE:")) {
                arrivee = ligne.substring("ARRIVEE:".length()).trim();
            }
        }

        return new String[]{depart, arrivee};
    }

    public String interpreterLieu(String texteLibre) {
        // 👇 Utilise bien le prompt "simple" (1 seul lieu), pas SYSTEM_PROMPT_DOUBLE
        String texte = appellerGeminiAvecFallbackDeCle(SYSTEM_PROMPT_SIMPLE, texteLibre, 3);
        return texte.trim();
    }

    /**
     * Appelle Gemini avec la clé principale. Si la clé principale renvoie un 429
     * (quota dépassé), on retente immédiatement avec la clé de secours avant
     * d'abandonner. Les erreurs serveur (5xx) déclenchent un retry classique
     * avec un court délai, sur la clé en cours d'utilisation.
     */
    private String appellerGeminiAvecFallbackDeCle(String systemPrompt, String texteUtilisateur, int maxTentativesParCle) {
        List<String> clesValides = apiKeys.stream()
                .map(String::trim)
                .filter(cle -> !cle.isBlank())
                .toList();

        if (clesValides.isEmpty()) {
            throw new RuntimeException("Aucune clé API Gemini configurée (gemini.api.keys est vide).");
        }

        RuntimeException derniereErreur = null;

        for (int c = 0; c < clesValides.size(); c++) {
            String cle = clesValides.get(c);
            int numeroCle = c + 1; // pour les logs, 1-indexé

            try {
                return appellerGeminiAvecCle(cle, systemPrompt, texteUtilisateur, maxTentativesParCle);
            } catch (org.springframework.web.client.HttpClientErrorException.TooManyRequests e) {
                System.out.println("Clé Gemini #" + numeroCle + "/" + clesValides.size() + " en quota dépassé, on tente la clé suivante...");
                derniereErreur = new RuntimeException("Quota dépassé sur la clé #" + numeroCle);
                // on continue la boucle -> tentative avec la clé suivante
            } catch (RuntimeException e) {
                // Erreur serveur après épuisement des retries, ou autre souci : on arrête là
                throw e;
            }
        }

        // Toutes les clés disponibles ont été épuisées (quota dépassé sur chacune)
        throw new RuntimeException(
                "Le service de recherche intelligente a atteint sa limite quotidienne sur les " + clesValides.size() + " clé(s) disponible(s). Réessaie demain, ou utilise la recherche classique.",
                derniereErreur
        );
    }

    @SuppressWarnings("unchecked")
    private String appellerGeminiAvecCle(String apiKey, String systemPrompt, String texteUtilisateur, int maxTentatives) {
        String url = UriComponentsBuilder.fromUriString(baseUrl())
                .queryParam("key", apiKey)
                .toUriString();

        Map<String, Object> body = Map.of(
                "system_instruction", Map.of(
                        "parts", List.of(Map.of("text", systemPrompt))
                ),
                "contents", List.of(
                        Map.of("parts", List.of(Map.of("text", texteUtilisateur)))
                ),
                "generationConfig", Map.of(
                        "thinkingConfig", Map.of("thinkingBudget", 0),
                        "temperature", 0,
                        "maxOutputTokens", 120
                )
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

        for (int i = 1; i <= maxTentatives; i++) {
            long debut = System.currentTimeMillis();
            try {
                Map<String, Object> response = restTemplate.postForObject(url, request, Map.class);
                String texte = extraireTexteReponse(response);
                System.out.println("⏱️ Gemini (" + modele + ") a répondu en " + (System.currentTimeMillis() - debut) + " ms : " + texte.replace("\n", " | "));
                return texte;

            } catch (org.springframework.web.client.HttpClientErrorException.TooManyRequests e) {
                // 👇 Remonté tel quel : c'est appellerGeminiAvecFallbackDeCle() qui décide
                // de basculer sur la clé suivante, pas la peine de retenter ici.
                throw e;
            } catch (org.springframework.web.client.ResourceAccessException e) {
                System.out.println("⏱️ Gemini n'a pas répondu après " + (System.currentTimeMillis() - debut) + " ms : " + e.getMessage());
                throw new RuntimeException("La recherche intelligente met trop de temps à répondre. Réessaie, ou utilise la recherche classique.");
            } catch (org.springframework.web.client.HttpServerErrorException e) {
                System.out.println("Gemini surchargé (tentative " + i + "/" + maxTentatives + ", " + (System.currentTimeMillis() - debut) + " ms), on réessaye...");
                if (i == maxTentatives) {
                    throw new RuntimeException("Gemini est temporairement indisponible, réessaie dans quelques instants.");
                }
                try {
                    Thread.sleep(1500);
                } catch (InterruptedException ignored) {}
            }
        }
        throw new RuntimeException("Échec de l'appel à Gemini.");
    }

    /**
     * Extrait le texte de la réponse Gemini, avec vérifications pour éviter
     * les NullPointerException peu explicites en cas de réponse d'erreur.
     */
    @SuppressWarnings("unchecked")
    private String extraireTexteReponse(Map<String, Object> response) {
        if (response == null) {
            throw new RuntimeException("Réponse vide de Gemini.");
        }
        if (response.containsKey("error")) {
            throw new RuntimeException("Erreur Gemini : " + response.get("error"));
        }

        List<Map<String, Object>> candidates = (List<Map<String, Object>>) response.get("candidates");
        if (candidates == null || candidates.isEmpty()) {
            throw new RuntimeException("Réponse Gemini invalide (aucun candidat) : " + response);
        }

        Map<String, Object> content = (Map<String, Object>) candidates.get(0).get("content");
        if (content == null) {
            throw new RuntimeException("Réponse Gemini invalide (aucun contenu) : " + response);
        }

        List<Map<String, Object>> parts = (List<Map<String, Object>>) content.get("parts");
        if (parts == null || parts.isEmpty()) {
            throw new RuntimeException("Réponse Gemini invalide (aucune partie de texte) : " + response);
        }

        String texte = (String) parts.get(0).get("text");
        if (texte == null) {
            throw new RuntimeException("Réponse Gemini invalide (texte manquant) : " + response);
        }

        return texte;
    }
}