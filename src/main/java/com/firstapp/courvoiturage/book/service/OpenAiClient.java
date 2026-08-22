package com.firstapp.courvoiturage.book.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Appelle l'API Gemini (generateContent) en convertissant vers/depuis le format
 * OpenAI utilisé par AssistantService, pour ne rien changer ailleurs dans le code.
 * Fait tourner automatiquement plusieurs clés API en cas de 429 (quota atteint).
 *
 * NOTE IMPORTANTE (Gemini 3.x) : les modèles Gemini 3.x renvoient un champ
 * "thoughtSignature" sur la partie functionCall de leur réponse. Ce signature
 * DOIT être renvoyé tel quel au tour suivant de la conversation, sinon l'API
 * répond avec une erreur 400 "Function call is missing a thought_signature".
 * On le fait transiter en le stockant dans function.thought_signature côté
 * format "OpenAI-like", puis on le réinjecte dans le part Gemini au retour.
 */
@Service
public class OpenAiClient {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${gemini.api.keys}")
    private String clesApiBrutes;

    @Value("${gemini.model:gemini-3.6-flash}")
    private String model;

    private List<String> clesApi;
    private final AtomicInteger indexCle = new AtomicInteger(0);

    public OpenAiClient(RestTemplate restTemplate, ObjectMapper objectMapper) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
    }

    private List<String> getClesApi() {
        if (clesApi == null) {
            clesApi = Arrays.asList(clesApiBrutes.split(","));
        }
        return clesApi;
    }

    private String urlEndpoint() {
        return "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent";
    }

    /**
     * Même signature que l'ancien client OpenAI : AssistantService n'a rien à changer.
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> chatCompletion(List<Map<String, Object>> messages, List<Map<String, Object>> tools) {
        Map<String, Object> corpsGemini = convertirVersFormatGemini(messages, tools);

        List<String> cles = getClesApi();
        RuntimeException derniereErreur = null;

        for (int tentative = 0; tentative < cles.size(); tentative++) {
            String cle = cles.get(indexCle.getAndUpdate(i -> (i + 1) % cles.size()));
            try {
                return appelerEtConvertir(cle, corpsGemini);
            } catch (HttpClientErrorException.TooManyRequests e) {
                derniereErreur = e; // clé limitée -> on essaie la suivante
            } catch (HttpClientErrorException.Forbidden | HttpClientErrorException.Unauthorized e) {
                derniereErreur = e; // clé invalide -> on essaie la suivante
            }
        }
        throw new RuntimeException("Toutes les clés Gemini sont indisponibles (quota ou clé invalide).", derniereErreur);
    }

    // ---------- Requête : OpenAI -> Gemini ----------

    @SuppressWarnings("unchecked")
    private Map<String, Object> convertirVersFormatGemini(List<Map<String, Object>> messages, List<Map<String, Object>> tools) {
        // 1) Retrouver, pour chaque tool_call_id, le nom de la fonction associée
        //    (Gemini a besoin du nom pour renvoyer le résultat, OpenAI le retrouve via l'id seul)
        Map<String, String> nomFonctionParToolCallId = new HashMap<>();
        for (Map<String, Object> m : messages) {
            List<Map<String, Object>> toolCalls = (List<Map<String, Object>>) m.get("tool_calls");
            if (toolCalls != null) {
                for (Map<String, Object> tc : toolCalls) {
                    String id = (String) tc.get("id");
                    Map<String, Object> function = (Map<String, Object>) tc.get("function");
                    nomFonctionParToolCallId.put(id, (String) function.get("name"));
                }
            }
        }

        String systemInstruction = null;
        List<Map<String, Object>> contents = new ArrayList<>();

        for (Map<String, Object> m : messages) {
            String role = (String) m.get("role");

            switch (role) {
                case "system" -> systemInstruction = (String) m.get("content");

                case "user" -> {
                    List<Map<String, Object>> parts = new ArrayList<>();
                    String texte = (String) m.get("content");
                    if (texte != null && !texte.isBlank()) {
                        parts.add(Map.of("text", texte));
                    }

                    // Support des messages vocaux : Gemini comprend l'audio nativement
                    // (transcription + compréhension en un seul appel, pas besoin d'un
                    // service de speech-to-text séparé).
                    String audioBase64 = (String) m.get("audioBase64");
                    String audioMimeType = (String) m.get("audioMimeType");
                    if (audioBase64 != null) {
                        Map<String, Object> inlineData = new LinkedHashMap<>();
                        inlineData.put("mimeType", audioMimeType != null ? audioMimeType : "audio/webm");
                        inlineData.put("data", audioBase64);
                        parts.add(Map.of("inlineData", inlineData));
                    }

                    contents.add(Map.of("role", "user", "parts", parts));
                }

                case "assistant" -> {
                    List<Map<String, Object>> parts = new ArrayList<>();
                    String texte = (String) m.get("content");
                    if (texte != null && !texte.isBlank()) {
                        parts.add(Map.of("text", texte));
                    }
                    List<Map<String, Object>> toolCalls = (List<Map<String, Object>>) m.get("tool_calls");
                    if (toolCalls != null) {
                        for (Map<String, Object> tc : toolCalls) {
                            Map<String, Object> function = (Map<String, Object>) tc.get("function");
                            String nom = (String) function.get("name");
                            Map<String, Object> args;
                            try {
                                args = objectMapper.readValue((String) function.get("arguments"), Map.class);
                            } catch (Exception e) {
                                args = Map.of();
                            }

                            Map<String, Object> functionCallPart = new LinkedHashMap<>();
                            functionCallPart.put("functionCall", Map.of("name", nom, "args", args));

                            // Réinjecte le thoughtSignature reçu précédemment de Gemini,
                            // sinon Gemini 3.x renvoie une erreur 400 au tour suivant.
                            Object thoughtSignature = function.get("thought_signature");
                            if (thoughtSignature != null) {
                                functionCallPart.put("thoughtSignature", thoughtSignature);
                            }

                            parts.add(functionCallPart);
                        }
                    }
                    if (!parts.isEmpty()) {
                        contents.add(Map.of("role", "model", "parts", parts));
                    }
                }

                case "tool" -> {
                    String toolCallId = (String) m.get("tool_call_id");
                    String nomFonction = nomFonctionParToolCallId.getOrDefault(toolCallId, "outil_inconnu");
                    Object resultatParsed;
                    try {
                        resultatParsed = objectMapper.readValue((String) m.get("content"), Object.class);
                    } catch (Exception e) {
                        resultatParsed = m.get("content");
                    }
                    contents.add(Map.of(
                            "role", "user",
                            "parts", List.of(Map.of(
                                    "functionResponse", Map.of(
                                            "name", nomFonction,
                                            "response", Map.of("result", resultatParsed)
                                    )
                            ))
                    ));
                }
            }
        }

        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("contents", contents);
        if (systemInstruction != null) {
            corps.put("systemInstruction", Map.of("parts", List.of(Map.of("text", systemInstruction))));
        }
        if (tools != null && !tools.isEmpty()) {
            corps.put("tools", List.of(Map.of("functionDeclarations", convertirToolsVersGemini(tools))));
        }
        corps.put("generationConfig", Map.of("temperature", 0.3));

        return corps;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> convertirToolsVersGemini(List<Map<String, Object>> toolsOpenAi) {
        List<Map<String, Object>> declarations = new ArrayList<>();
        for (Map<String, Object> tool : toolsOpenAi) {
            Map<String, Object> function = (Map<String, Object>) tool.get("function");
            Map<String, Object> declaration = new LinkedHashMap<>();
            declaration.put("name", function.get("name"));
            declaration.put("description", function.get("description"));
            if (function.get("parameters") != null) {
                declaration.put("parameters", function.get("parameters"));
            }
            declarations.add(declaration);
        }
        return declarations;
    }

    // ---------- Appel HTTP + Réponse : Gemini -> OpenAI ----------

    @SuppressWarnings("unchecked")
    private Map<String, Object> appelerEtConvertir(String cle, Map<String, Object> corpsGemini) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<Map<String, Object>> requete = new HttpEntity<>(corpsGemini, headers);
        String url = urlEndpoint() + "?key=" + cle;

        Map<String, Object> reponse = restTemplate.exchange(
                url, HttpMethod.POST, requete, Map.class).getBody();

        if (reponse == null) {
            throw new RuntimeException("Réponse vide de l'API Gemini.");
        }

        List<Map<String, Object>> candidates = (List<Map<String, Object>>) reponse.get("candidates");
        if (candidates == null || candidates.isEmpty()) {
            throw new RuntimeException("Aucune réponse générée par Gemini.");
        }

        Map<String, Object> content = (Map<String, Object>) candidates.get(0).get("content");
        List<Map<String, Object>> parts = (List<Map<String, Object>>) content.get("parts");

        StringBuilder texte = new StringBuilder();
        List<Map<String, Object>> toolCalls = new ArrayList<>();

        for (Map<String, Object> part : parts) {
            if (part.containsKey("text")) {
                texte.append((String) part.get("text"));
            }
            if (part.containsKey("functionCall")) {
                Map<String, Object> fc = (Map<String, Object>) part.get("functionCall");
                String nom = (String) fc.get("name");
                Map<String, Object> args = (Map<String, Object>) fc.getOrDefault("args", Map.of());

                // Récupère le thoughtSignature renvoyé par Gemini pour ce functionCall.
                // Il faudra le renvoyer tel quel au prochain appel (voir convertirVersFormatGemini).
                String thoughtSignature = (String) part.get("thoughtSignature");

                String argumentsJson;
                try {
                    argumentsJson = objectMapper.writeValueAsString(args);
                } catch (Exception e) {
                    argumentsJson = "{}";
                }

                Map<String, Object> function = new LinkedHashMap<>();
                function.put("name", nom);
                function.put("arguments", argumentsJson);
                if (thoughtSignature != null) {
                    function.put("thought_signature", thoughtSignature);
                }

                Map<String, Object> toolCall = new LinkedHashMap<>();
                toolCall.put("id", "call_" + UUID.randomUUID());
                toolCall.put("type", "function");
                toolCall.put("function", function);

                toolCalls.add(toolCall);
            }
        }

        Map<String, Object> messageOpenAiShape = new LinkedHashMap<>();
        messageOpenAiShape.put("role", "assistant");
        messageOpenAiShape.put("content", texte.length() > 0 ? texte.toString() : null);
        if (!toolCalls.isEmpty()) {
            messageOpenAiShape.put("tool_calls", toolCalls);
        }

        return messageOpenAiShape;
    }
}