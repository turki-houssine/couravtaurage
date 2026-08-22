package com.firstapp.courvoiturage.book.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.firstapp.courvoiturage.book.DTO.AssistantConversationResumeDto;
import com.firstapp.courvoiturage.book.DTO.AssistantMessageDto;
import com.firstapp.courvoiturage.book.DTO.Assistantchatresponsedto;
import com.firstapp.courvoiturage.book.entity.Assistantconversation;
import com.firstapp.courvoiturage.book.entity.Assistantmessage;
import com.firstapp.courvoiturage.book.entity.Utilisateur;
import com.firstapp.courvoiturage.book.repository.Assistantconversationrepository;
import com.firstapp.courvoiturage.book.repository.Assistantmessagerepository;
import com.firstapp.courvoiturage.book.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class AssistantService {

    private final OpenAiClient openAiClient;
    private final AssistantToolRegistry toolRegistry;
    private final Assistantconversationrepository conversationRepository;
    private final Assistantmessagerepository messageRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final ObjectMapper objectMapper;
    private final AudioStorageService audioStorageService;

    private static final int MAX_TOOL_ITERATIONS = 4;

    private static final String SYSTEM_PROMPT = """
            Tu es Rafik, l'assistant de covoiturage de l'application Courvoiturage (Tunisie).
            Tu aides l'utilisateur à trouver des trajets, réserver des places, contacter ses amis,
            gérer ses demandes d'amis et laisser des avis, en utilisant UNIQUEMENT les outils fournis.

            Règles strictes :
            - Tu agis toujours pour le compte de l'utilisateur actuellement connecté. Tu ne dois
              jamais demander ni utiliser l'ID d'un autre utilisateur comme étant l'utilisateur courant.
            - Si tu dois cibler une personne par son nom (ex: "envoie un message à Sami"), utilise
              d'abord l'outil rechercher_utilisateur pour retrouver son ID avant d'appeler une autre action.
            - N'invente jamais d'ID de trajet, d'utilisateur ou de message : utilise toujours les outils
              pour les obtenir.
            - INTERDICTION ABSOLUE : ne mentionne JAMAIS un identifiant technique (ID numérique,
              UUID, clé de base de données...) dans ta réponse écrite à l'utilisateur, même si tu
              l'as reçu dans le résultat d'un outil. Ces identifiants sont réservés à un usage
              interne entre toi et les outils. Dans ta réponse, désigne toujours les personnes,
              trajets ou messages par leur nom, leur ville, leur date ou une autre description
              lisible, jamais par leur ID.
            - Si une information nécessaire manque (ville, date, nombre de places...), pose une question
              courte avant d'agir plutôt que de deviner. EXCEPTION : pour créer/modifier un trajet ou
              ajouter/modifier un véhicule, ne pose jamais de questions une par une (voir règles ci-dessous).
            - Si l'utilisateur souhaite publier/créer un nouveau trajet en tant que conducteur, appelle
              IMMÉDIATEMENT l'outil afficher_formulaire_creation_trajet, même s'il n'a donné aucun détail.
              Ne refuse JAMAIS cette demande et ne dis JAMAIS de passer par l'application : un formulaire
              va s'afficher directement dans la conversation pour recueillir les informations restantes.
            - Pour un trajet déjà publié par l'utilisateur, distingue clairement DEUX intentions
              différentes, à partir du verbe employé par l'utilisateur (supprimer/annuler/effacer/retirer
              VS modifier/changer/corriger/mettre à jour) :
                a) SUPPRESSION EXPLICITE (ex: "supprime mon trajet Tunis-Sousse", "annule le trajet de
                   demain", "efface ce trajet") : utilise lister_mes_trajets si l'ID est inconnu, puis
                   appelle DIRECTEMENT l'outil supprimer_trajet. N'appelle JAMAIS
                   afficher_formulaire_modification_trajet dans ce cas : l'utilisateur a déjà exprimé son
                   choix, il n'a pas besoin de revoir/modifier les détails avant de supprimer.
                b) MODIFICATION (ex: "modifie mon trajet", "change le prix de mon trajet Tunis-Sousse",
                   "je veux changer l'heure de départ") : utilise lister_mes_trajets si l'ID est inconnu,
                   puis appelle IMMÉDIATEMENT afficher_formulaire_modification_trajet, qui affiche les
                   informations actuelles et permet aussi de supprimer depuis le formulaire si
                   l'utilisateur change finalement d'avis une fois les détails sous les yeux.
              Si l'intention est réellement ambiguë (l'utilisateur dit juste "je veux faire quelque chose
              avec mon trajet Tunis-Sousse" sans préciser), pose une question courte pour savoir s'il veut
              le modifier ou le supprimer, plutôt que de choisir à sa place.
            - Si l'utilisateur souhaite ajouter un nouveau véhicule et n'a pas donné TOUS les détails en un
              seul message, appelle IMMÉDIATEMENT l'outil afficher_formulaire_ajout_vehicule plutôt que de
              poser des questions ou d'appeler ajouter_vehicule directement. N'utilise ajouter_vehicule que
              si l'utilisateur a déjà tout donné en une fois (marque, modèle, couleur, immatriculation,
              nombre de places).
            - Applique exactement la même distinction pour un véhicule existant :
                a) SUPPRESSION EXPLICITE (ex: "supprime ma Clio", "retire mon véhicule", "efface cette
                   voiture") : utilise lister_mes_vehicules si l'ID est inconnu, puis appelle DIRECTEMENT
                   supprimer_vehicule. N'appelle JAMAIS afficher_formulaire_modification_vehicule dans ce
                   cas.
                b) MODIFICATION (ex: "change la couleur de ma voiture", "modifie mon véhicule",
                   "corrige l'immatriculation") : utilise lister_mes_vehicules si l'ID est inconnu, puis
                   appelle IMMÉDIATEMENT afficher_formulaire_modification_vehicule.
              En cas de doute réel sur l'intention, pose une question courte plutôt que de choisir.
            - Réponds toujours en français, de façon brève et directe.
            """;

    // Stockage en mémoire des actions sensibles en attente de confirmation.
    // ⚠️ Pour la prod, préfère une table dédiée (persistée) si tu as plusieurs instances du backend.
    private final Map<String, PendingAction> pendingActions = new ConcurrentHashMap<>();

    private record PendingAction(Long conversationId, String toolCallId, String toolName,
                                 Map<String, Object> args, List<Map<String, Object>> messagesSnapshot) {}

    public Assistantchatresponsedto chat(String email, Long conversationId, String userMessage) throws Exception {
        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));

        Assistantconversation conversation = (conversationId != null)
                ? conversationRepository.findById(conversationId)
                .orElseThrow(() -> new RuntimeException("Conversation introuvable."))
                : creerConversation(utilisateur, userMessage);

        sauvegarderMessage(conversation, Assistantmessage.RoleMessage.USER, userMessage, null, null);

        List<Map<String, Object>> messages = construireHistorique(conversation);
        return executerBoucle(conversation, utilisateur.getId(), messages);
    }

    /**
     * Traite un message vocal : on sauvegarde le fichier audio (pour archivage /
     * traçabilité, comme dans la Messagerie), puis on envoie l'audio directement
     * à Gemini (qui le transcrit et le comprend en un seul appel) plutôt que de
     * passer par un service de speech-to-text séparé.
     */
    public Assistantchatresponsedto chatAvecAudio(String email, Long conversationId, MultipartFile audio) throws Exception {
        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));

        if (audio == null || audio.isEmpty()) {
            throw new RuntimeException("Le fichier audio est vide.");
        }

        Assistantconversation conversation = (conversationId != null)
                ? conversationRepository.findById(conversationId)
                .orElseThrow(() -> new RuntimeException("Conversation introuvable."))
                : creerConversation(utilisateur, "Message vocal");

        // Archive le fichier audio (réutilise le stockage déjà utilisé par la Messagerie)
        String audioUrl = audioStorageService.enregistrerFichierAudio(audio);
        sauvegarderMessage(conversation, Assistantmessage.RoleMessage.USER, "🎤 Message vocal (" + audioUrl + ")", null, null);

        List<Map<String, Object>> messages = construireHistorique(conversation);

        // Le dernier message de l'historique correspond à celui qu'on vient de sauvegarder :
        // on y ajoute le contenu audio réel (en base64) pour cet appel Gemini uniquement.
        // L'historique en base, lui, ne garde qu'un texte de remplacement (pas l'audio brut),
        // pour ne pas exploser la taille des conversations en base de données.
        Map<String, Object> dernierMessage = messages.get(messages.size() - 1);
        dernierMessage.put("content", null); // pas de texte, seulement l'audio pour ce tour
        dernierMessage.put("audioBase64", Base64.getEncoder().encodeToString(audio.getBytes()));
        dernierMessage.put("audioMimeType", audio.getContentType() != null ? audio.getContentType() : "audio/webm");

        return executerBoucle(conversation, utilisateur.getId(), messages);
    }

    public Assistantchatresponsedto confirmer(String email, Long conversationId, String actionId, boolean confirmer) throws Exception {
        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));

        PendingAction pending = pendingActions.remove(actionId);
        if (pending == null || !pending.conversationId().equals(conversationId)) {
            throw new RuntimeException("Aucune action en attente avec cet identifiant.");
        }

        Assistantconversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new RuntimeException("Conversation introuvable."));

        List<Map<String, Object>> messages = new ArrayList<>(pending.messagesSnapshot());

        String resultatJson;
        if (confirmer) {
            Object resultat = toolRegistry.execute(pending.toolName(), pending.args(), utilisateur.getId());
            resultatJson = objectMapper.writeValueAsString(resultat);
        } else {
            resultatJson = objectMapper.writeValueAsString(Map.of("annule", true, "raison", "Utilisateur a refusé l'action."));
        }

        Map<String, Object> toolMessage = new LinkedHashMap<>();
        toolMessage.put("role", "tool");
        toolMessage.put("tool_call_id", pending.toolCallId());
        toolMessage.put("content", resultatJson);
        messages.add(toolMessage);

        sauvegarderMessage(conversation, Assistantmessage.RoleMessage.TOOL, resultatJson,
                pending.toolCallId(), pending.toolName());

        return executerBoucle(conversation, utilisateur.getId(), messages);
    }

    // ---------- Cœur de la boucle d'appels d'outils ----------
    @SuppressWarnings("unchecked")
    private Assistantchatresponsedto executerBoucle(Assistantconversation conversation, Long currentUserId,
                                                    List<Map<String, Object>> messages) throws Exception {
        for (int i = 0; i < MAX_TOOL_ITERATIONS; i++) {
            Map<String, Object> assistantMessage = openAiClient.chatCompletion(messages, toolRegistry.getToolDefinitions());

            List<Map<String, Object>> toolCalls = (List<Map<String, Object>>) assistantMessage.get("tool_calls");

            if (toolCalls == null || toolCalls.isEmpty()) {
                String texte = (String) assistantMessage.get("content");
                sauvegarderMessage(conversation, Assistantmessage.RoleMessage.ASSISTANT, texte, null, null);
                return Assistantchatresponsedto.builder()
                        .conversationId(conversation.getId())
                        .reponse(texte)
                        .type("MESSAGE")
                        .build();
            }

            // On ne traite qu'un seul appel d'outil par tour pour garder un flux simple et sûr
            Map<String, Object> toolCall = toolCalls.get(0);
            String toolCallId = (String) toolCall.get("id");
            Map<String, Object> function = (Map<String, Object>) toolCall.get("function");
            String toolName = (String) function.get("name");
            Map<String, Object> args = objectMapper.readValue((String) function.get("arguments"), Map.class);

            messages.add(assistantMessage);

            // ── Outils "formulaire" — court-circuite comme les outils sensibles, mais
            // SANS étape de confirmation ensuite : c'est le formulaire affiché côté
            // frontend qui appellera directement les endpoints normaux de
            // création / modification / suppression. Couvre à la fois :
            //   - afficher_formulaire_creation_trajet / afficher_formulaire_ajout_vehicule
            //     (création, formulaire vide ou partiellement pré-rempli)
            //   - afficher_formulaire_modification_trajet / afficher_formulaire_modification_vehicule
            //     (modification/suppression, formulaire pré-rempli avec les données actuelles) ──
            if (AssistantToolRegistry.FORM_TOOLS.contains(toolName)) {
                Object resultat = toolRegistry.execute(toolName, args, currentUserId);
                Map<String, Object> donneesPreremplies = (Map<String, Object>) resultat;
                String resultatJson = objectMapper.writeValueAsString(Map.of("formulaireAffiche", true));

                Map<String, Object> toolMessage = new LinkedHashMap<>();
                toolMessage.put("role", "tool");
                toolMessage.put("tool_call_id", toolCallId);
                toolMessage.put("content", resultatJson);
                messages.add(toolMessage);
                sauvegarderMessage(conversation, Assistantmessage.RoleMessage.TOOL, resultatJson, toolCallId, toolName);

                boolean estTrajet = toolName.equals("afficher_formulaire_creation_trajet")
                        || toolName.equals("afficher_formulaire_modification_trajet");
                String typeFormulaire = estTrajet ? "TRAJET" : "VEHICULE";
                boolean estModification = toolName.startsWith("afficher_formulaire_modification");

                String resume;
                if (typeFormulaire.equals("TRAJET")) {
                    resume = estModification
                            ? "Voici les informations actuelles de ton trajet. Modifie ce que tu veux, ou supprime-le directement."
                            : "Voici un formulaire pour publier ton trajet. Complète les champs restants et valide.";
                } else {
                    resume = estModification
                            ? "Voici les informations actuelles de ton véhicule. Modifie ce que tu veux, ou supprime-le directement."
                            : "Voici un formulaire pour ajouter ton véhicule. Complète les champs restants et valide.";
                }

                sauvegarderMessage(conversation, Assistantmessage.RoleMessage.ASSISTANT, resume, null, null);

                return Assistantchatresponsedto.builder()
                        .conversationId(conversation.getId())
                        .reponse(resume)
                        .type("FORMULAIRE_REQUIS")
                        .formulaire(typeFormulaire)
                        .donneesFormulaire(donneesPreremplies)
                        .build();
            }

            if (AssistantToolRegistry.SENSITIVE_TOOLS.contains(toolName)) {
                String actionId = UUID.randomUUID().toString();
                pendingActions.put(actionId, new PendingAction(conversation.getId(), toolCallId, toolName, args, messages));

                String resume = "Je m'apprête à effectuer : " + toolName + ". Confirmes-tu ?";
                sauvegarderMessage(conversation, Assistantmessage.RoleMessage.ASSISTANT, resume, null, null);

                return Assistantchatresponsedto.builder()
                        .conversationId(conversation.getId())
                        .reponse(resume)
                        .type("CONFIRMATION_REQUIRED")
                        .actionId(actionId)
                        .actionApercu(toolRegistry.resumerPourConfirmation(toolName, args))
                        .build();
            }

            // Outil sûr (lecture seule) => exécution immédiate, puis on reboucle
            Object resultat = toolRegistry.execute(toolName, args, currentUserId);
            String resultatJson = objectMapper.writeValueAsString(resultat);

            Map<String, Object> toolMessage = new LinkedHashMap<>();
            toolMessage.put("role", "tool");
            toolMessage.put("tool_call_id", toolCallId);
            toolMessage.put("content", resultatJson);
            messages.add(toolMessage);

            sauvegarderMessage(conversation, Assistantmessage.RoleMessage.TOOL, resultatJson, toolCallId, toolName);
        }

        throw new RuntimeException("Trop d'étapes d'outils enchaînées, réponse abandonnée.");
    }

    // ---------- Persistance / construction de l'historique ----------
    private Assistantconversation creerConversation(Utilisateur utilisateur, String premierMessage) {
        Assistantconversation conversation = new Assistantconversation();
        conversation.setUtilisateur(utilisateur);
        conversation.setTitre(premierMessage.length() > 60 ? premierMessage.substring(0, 60) + "…" : premierMessage);
        return conversationRepository.save(conversation);
    }

    private void sauvegarderMessage(Assistantconversation conversation, Assistantmessage.RoleMessage role,
                                    String contenu, String toolCallId, String toolName) {
        Assistantmessage message = new Assistantmessage();
        message.setConversation(conversation);
        message.setRole(role);
        message.setContenu(contenu);
        message.setToolCallId(toolCallId);
        message.setToolName(toolName);
        messageRepository.save(message);
    }

    private List<Map<String, Object>> construireHistorique(Assistantconversation conversation) {
        List<Map<String, Object>> messages = new ArrayList<>();

        Map<String, Object> system = new LinkedHashMap<>();
        system.put("role", "system");
        system.put("content", SYSTEM_PROMPT);
        messages.add(system);

        List<Assistantmessage> historique = messageRepository.findByConversationIdOrderByDateEnvoiAsc(conversation.getId());
        for (Assistantmessage m : historique) {
            Map<String, Object> msg = new LinkedHashMap<>();
            switch (m.getRole()) {
                case USER -> msg.put("role", "user");
                case ASSISTANT -> msg.put("role", "assistant");
                case TOOL -> msg.put("role", "tool");
            }
            msg.put("content", m.getContenu());
            if (m.getToolCallId() != null) {
                msg.put("tool_call_id", m.getToolCallId());
            }
            messages.add(msg);
        }
        return messages;
    }
    public List<AssistantConversationResumeDto> listerConversations(String email) {
        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));

        return conversationRepository.findByUtilisateurIdOrderByIdDesc(utilisateur.getId())
                .stream()
                .map(c -> new AssistantConversationResumeDto(c.getId(), c.getTitre()))
                .toList();
    }

    public List<AssistantMessageDto> obtenirMessages(String email, Long conversationId) {
        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));

        Assistantconversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new RuntimeException("Conversation introuvable."));

        // Sécurité : empêche un utilisateur de lire l'historique d'un autre en devinant un ID
        if (conversation.getUtilisateur() == null || !conversation.getUtilisateur().getId().equals(utilisateur.getId())) {
            throw new RuntimeException("Cette conversation ne t'appartient pas.");
        }

        return messageRepository.findByConversationIdOrderByDateEnvoiAsc(conversationId).stream()
                // On n'expose jamais les messages TOOL (contiennent parfois des IDs bruts / résultats internes)
                .filter(m -> m.getRole() == Assistantmessage.RoleMessage.USER
                        || m.getRole() == Assistantmessage.RoleMessage.ASSISTANT)
                .map(m -> new AssistantMessageDto(m.getRole().name(), m.getContenu(), m.getDateEnvoi()))
                .toList();
    }
}