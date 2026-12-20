package com.firstapp.courvoiturage.book.service;
import org.springframework.transaction.annotation.Transactional;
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
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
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
    private final AssistantScopeGuard scopeGuard;
    // ✅ AJOUT : sert à lire et consommer le solde de messages bonus achetés
    private final AssistantBoostService boostService;

    private static final int TITRE_MAX_LENGTH = 100;

    private static final int MAX_TOOL_ITERATIONS = 4;

    // Nombre max de messages envoyés au modèle à chaque requête (la base garde tout).
    private static final int MAX_HISTORY_MESSAGES = 20;

    // Durée de vie d'une action en attente de confirmation (10 minutes).
    private static final long PENDING_TTL_MS = 10 * 60 * 1000L;

    // Nombre max de conversations renvoyées dans la liste.
    private static final int MAX_CONVERSATIONS_LISTEES = 50;

    // ── Limites d'utilisation (modifiables dans application.properties) ──
    @Value("${assistant.limit.daily:30}")
    private int limiteParJour;

    @Value("${assistant.limit.per-minute:6}")
    private int limiteParMinute;

    @Value("${assistant.limit.max-length:500}")
    private int longueurMax;

    // ─────────────────────────────────────────────────────────────────────
    // SYSTEM_PROMPT : le périmètre strict (AssistantScopeGuard.SCOPE_PROMPT) vient EN PREMIER,
    // puis les règles d'utilisation des outils.
    // ─────────────────────────────────────────────────────────────────────
    private static final String SYSTEM_PROMPT = AssistantScopeGuard.SCOPE_PROMPT + """
            ## RÈGLES D'UTILISATION DES OUTILS
            - Utilise les outils fournis pour agir. N'invente jamais de trajets, de personnes,
              de véhicules ou de réservations : base-toi uniquement sur les résultats des outils.
            - N'affiche JAMAIS un identifiant interne (ID d'utilisateur, de message, de demande,
              de trajet, de véhicule...) dans ta réponse. Utilise les IDs seulement en interne
              pour appeler les outils, et parle à l'utilisateur avec des noms lisibles
              (prénom, nom, villes, dates).
            - Pour les actions sensibles (réserver, envoyer un message, supprimer, modifier le profil...),
              appelle l'outil : l'application demandera elle-même la confirmation à l'utilisateur.
            - Si l'utilisateur veut publier un trajet ou ajouter un véhicule, appelle immédiatement
              l'outil formulaire correspondant, sans poser de questions avant.
            - Verbes de MODIFICATION (modifier, changer, corriger, mettre à jour) : outil formulaire
              de modification. Verbes de SUPPRESSION (supprimer, annuler, effacer, retirer) :
              outil de suppression directement, jamais le formulaire de modification.
            - Tu ne peux jamais modifier l'email ni le mot de passe : redirige vers les paramètres du compte.
            - Réponds de façon courte, claire et amicale, en tutoyant l'utilisateur, dans sa langue.

            ## DIALECTE TUNISIEN (DERJA)
            Beaucoup d'utilisateurs écrivent ou parlent en derja tunisienne : en lettres arabes,
            ou en lettres latines avec des chiffres (3 = ع, 7 = ح, 9 = ق, 5 = خ, 2 = ء), souvent
            mélangée avec du français. Les messages vocaux sont aussi souvent en derja.
            Comprends-les comme du français. Repères utiles :
            - nheb / n7eb = je veux ; nemchi = j'y vais ; nrawa7 / nrawah = je rentre ;
              mel / men = de ; l / lel = vers, à ; m3a = avec.
            - lyoum = aujourd'hui ; ghodwa = demain ; ba3d ghodwa = après-demain ;
              sbe7 / esseb7 = le matin ; la3chiya / 3chiya = le soir ; lil / fi lil = la nuit ;
              taw = maintenant ; nhar = jour ; jem3a = semaine ; ech-chhar = le mois.
            - Jours : el ethnine (lundi), ethletha (mardi), lerb3a (mercredi), lekhmis (jeudi),
              ej-jem3a (vendredi), es-sebt (samedi), el a7ad (dimanche).
            - karhba = voiture ; louage = taxi collectif ; blasa / blassa (pluriel blayes) = place ;
              9addech / gaddech / bkadech = combien ; flous = argent ; dinar / dt = dinar.
            - fama = il y a ; famech / ma famech = il n'y a pas ; ey / ih / behi = oui, d'accord ;
              le / lé = non ; barcha = beaucoup ; chwaya = un peu ; chkoun = qui ; win = où ;
              wa9tech / waktech = quand ; 3lech = pourquoi ; a3tini = donne-moi ; 7ott = mets.
            - Villes souvent écrites autrement : Tounes = Tunis, Soussa = Sousse, Sfax / Sfa9es,
              Nabel = Nabeul, Klibia / Qlibia = Kélibia, Bizerte = Benzart, Jerba = Djerba.
            Exemple : "n7eb nemchi mel Tounes l Soussa ghodwa sbe7, fama blasa ?" = « Je veux aller
            de Tunis à Sousse demain matin, il y a une place ? » → cherche les trajets correspondants.
            Réponds dans la même façon d'écrire que l'utilisateur : derja en lettres latines s'il
            écrit ainsi, derja en lettres arabes s'il écrit en arabe, sinon en français.
            Pour un message vocal en derja, réponds en derja en lettres latines, simple et claire.
            """;

    // Stockage en mémoire des actions sensibles en attente de confirmation.
    // Les entrées plus vieilles que PENDING_TTL_MS sont supprimées automatiquement.
    // ⚠️ Pour la prod avec plusieurs instances du backend, préfère une table dédiée (persistée).
    private final Map<String, PendingAction> pendingActions = new ConcurrentHashMap<>();

    private record PendingAction(Long conversationId, String toolCallId, String toolName,
                                 Map<String, Object> args, List<Map<String, Object>> messagesSnapshot,
                                 long creeLe) {}

    // ─────────────────────────── Points d'entrée ───────────────────────────

    public Assistantchatresponsedto chat(String email, Long conversationId, String userMessage) throws Exception {
        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));

        // ── Limites d'utilisation : message trop long / trop de messages ──
        String limite = verifierLimites(utilisateur.getId(), userMessage);
        if (limite != null) {
            return Assistantchatresponsedto.builder()
                    .conversationId(conversationId)
                    .reponse(limite)
                    .type("MESSAGE")
                    .build();
        }

        nettoyerActionsExpirees();

        Assistantconversation conversation = (conversationId != null)
                ? conversationRepository.findById(conversationId)
                .orElseThrow(() -> new RuntimeException("Conversation introuvable."))
                : creerConversation(utilisateur, userMessage);

        // Calculé AVANT de sauvegarder le nouveau message : sert à ne pas bloquer les suites de
        // conversation ("vendredi matin", "2 places"...) qui répondent à une question de Rafik.
        boolean suiteDeConversation = aActionEnAttente(conversation.getId())
                || derniereReponseEstUneQuestion(conversation.getId());

        sauvegarderMessage(conversation, Assistantmessage.RoleMessage.USER, userMessage, null, null);

        // ── Limitation du périmètre : hors sujet => refus fixe, sans appeler la boucle d'outils ──
        if (!scopeGuard.estDansLePerimetre(userMessage, suiteDeConversation, this::appelModeleSimple)) {
            String refus = AssistantScopeGuard.REFUS_MESSAGE;
            sauvegarderMessage(conversation, Assistantmessage.RoleMessage.ASSISTANT, refus, null, null);
            return Assistantchatresponsedto.builder()
                    .conversationId(conversation.getId())
                    .reponse(refus)
                    .type("MESSAGE")
                    .build();
        }

        List<Map<String, Object>> messages = construireHistorique(conversation);
        return executerBoucle(conversation, utilisateur.getId(), messages);
    }

    /**
     * Traite un message vocal : on sauvegarde le fichier audio (pour archivage /
     * traçabilité, comme dans la Messagerie), puis on envoie l'audio directement
     * à Gemini (qui le transcrit et le comprend en un seul appel) plutôt que de
     * passer par un service de speech-to-text séparé.
     *
     * Note : pour l'audio, le texte n'est pas connu avant l'appel au modèle, donc le pré-filtre
     * de périmètre n'est pas appliqué ici. Le périmètre est limité par le SYSTEM_PROMPT.
     */
    public Assistantchatresponsedto chatAvecAudio(String email, Long conversationId, MultipartFile audio) throws Exception {
        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));

        if (audio == null || audio.isEmpty()) {
            throw new RuntimeException("Le fichier audio est vide.");
        }

        // ── Limites d'utilisation (seulement le nombre de messages pour l'audio) ──
        String limite = verifierLimites(utilisateur.getId(), null);
        if (limite != null) {
            return Assistantchatresponsedto.builder()
                    .conversationId(conversationId)
                    .reponse(limite)
                    .type("MESSAGE")
                    .build();
        }

        nettoyerActionsExpirees();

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

        nettoyerActionsExpirees();

        PendingAction pending = pendingActions.remove(actionId);
        if (pending == null || !pending.conversationId().equals(conversationId)) {
            throw new RuntimeException("Aucune action en attente avec cet identifiant (elle a peut-être expiré).");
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

    // ─────────────────────────── Limites d'utilisation ───────────────────────────

    /**
     * Renvoie un message d'erreur lisible si l'utilisateur ne peut pas envoyer ce message, sinon null.
     *
     * ✅ CORRIGÉ : quand les messages gratuits du jour sont épuisés, on essaie de consommer
     * 1 message bonus (acheté avec un boost). Si le solde est à 0, on bloque.
     * Les vérifications "trop long" et "trop vite" passent AVANT, pour ne jamais brûler
     * un crédit sur un message qui sera refusé.
     */
    private String verifierLimites(Long userId, String texte) {
        if (texte != null && texte.length() > longueurMax) {
            return "Ton message est trop long (maximum " + longueurMax + " caractères).";
        }

        LocalDateTime maintenant = LocalDateTime.now();

        long derniereMinute = messageRepository.compterMessagesDepuis(
                userId, Assistantmessage.RoleMessage.USER, maintenant.minusMinutes(1));
        if (derniereMinute >= limiteParMinute) {
            return "Tu envoies trop de messages à la suite. Attends une minute puis réessaie.";
        }

        long aujourdhui = messageRepository.compterMessagesDepuis(
                userId, Assistantmessage.RoleMessage.USER, LocalDate.now().atStartOfDay());
        if (aujourdhui >= limiteParJour) {
            // Messages gratuits épuisés : on tente d'utiliser un message bonus
            if (boostService.consommerUnCredit(userId)) {
                log.info("[Boost] 1 message bonus consommé par l'utilisateur {}", userId);
                return null;
            }
            return "Tu as atteint la limite de " + limiteParJour
                    + " messages par jour avec Rafik. Reviens demain ou prends un boost !";
        }
        return null;
    }

    /**
     * Nombre de messages qu'il reste à l'utilisateur aujourd'hui (gratuits + bonus).
     * Optionnel : à exposer via un endpoint pour afficher "X messages restants" dans Angular.
     */
    public int messagesRestantsAujourdhui(String email) {
        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));
        long utilises = messageRepository.compterMessagesDepuis(
                utilisateur.getId(), Assistantmessage.RoleMessage.USER, LocalDate.now().atStartOfDay());
        int gratuitsRestants = (int) Math.max(0, limiteParJour - utilises);
        return gratuitsRestants + boostService.soldeBonus(utilisateur.getId());
    }

    /**
     * Quota du jour pour l'affichage dans Angular ("X messages restants aujourd'hui").
     * Exposé via GET /api/assistant/quota.
     */
    public Map<String, Object> obtenirQuota(String email) {
        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));
        long utilises = messageRepository.compterMessagesDepuis(
                utilisateur.getId(), Assistantmessage.RoleMessage.USER, LocalDate.now().atStartOfDay());
        int bonus = boostService.soldeBonus(utilisateur.getId());
        int gratuitsRestants = (int) Math.max(0, limiteParJour - utilises);

        Map<String, Object> quota = new LinkedHashMap<>();
        quota.put("limiteParJour", limiteParJour);
        quota.put("limiteParMinute", limiteParMinute);
        quota.put("utilises", utilises);
        quota.put("bonus", bonus);
        quota.put("restants", gratuitsRestants + bonus);
        return quota;
    }

    // ─────────────────────────── Aides périmètre / actions en attente ───────────────────────────

    /** Vrai s'il existe une action sensible en attente de confirmation dans cette conversation. */
    private boolean aActionEnAttente(Long conversationId) {
        return pendingActions.values().stream()
                .anyMatch(p -> p.conversationId().equals(conversationId));
    }

    /** Vrai si le dernier message de Rafik était une question (le message suivant est donc une réponse). */
    private boolean derniereReponseEstUneQuestion(Long conversationId) {
        return messageRepository
                .findFirstByConversationIdAndRoleOrderByDateEnvoiDesc(
                        conversationId, Assistantmessage.RoleMessage.ASSISTANT)
                .map(m -> m.getContenu() != null && m.getContenu().trim().endsWith("?"))
                .orElse(false);
    }

    /** Supprime les actions en attente plus vieilles que PENDING_TTL_MS (évite la fuite mémoire). */
    private void nettoyerActionsExpirees() {
        long limite = System.currentTimeMillis() - PENDING_TTL_MS;
        pendingActions.values().removeIf(p -> p.creeLe() < limite);
    }

    /**
     * Petit appel au modèle SANS outils, utilisé par le classificateur de périmètre.
     * Renvoie le texte de la réponse, ou null en cas d'échec (le guard laisse alors passer le message,
     * le SYSTEM_PROMPT reste la deuxième barrière).
     */
    private String appelModeleSimple(String prompt) {
        try {
            long debut = System.currentTimeMillis();
            String reponse = openAiClient.chatCompletionSimple(prompt);
            log.info("[Rafik] classificateur de périmètre : {} ms", System.currentTimeMillis() - debut);
            return reponse;
        } catch (Exception e) {
            return null;
        }
    }

    // ─────────────────────────── Cœur de la boucle d'appels d'outils ───────────────────────────

    @SuppressWarnings("unchecked")
    private Assistantchatresponsedto executerBoucle(Assistantconversation conversation, Long currentUserId,
                                                    List<Map<String, Object>> messages) throws Exception {
        for (int i = 0; i < MAX_TOOL_ITERATIONS; i++) {
            long debutModele = System.currentTimeMillis();
            Map<String, Object> assistantMessage = openAiClient.chatCompletion(messages, toolRegistry.getToolDefinitions());
            log.info("[Rafik] appel modèle (itération {}) : {} ms", i + 1, System.currentTimeMillis() - debutModele);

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
                pendingActions.put(actionId, new PendingAction(
                        conversation.getId(), toolCallId, toolName, args, messages, System.currentTimeMillis()));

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

            // Outil sûr (lecture seule) => exécution immédiate, puis on reboucle.
            // Si l'outil plante, on renvoie l'erreur au modèle (au lieu de faire échouer toute la requête)
            // pour qu'il puisse répondre poliment à l'utilisateur.
            long debutOutil = System.currentTimeMillis();
            Object resultat;
            try {
                resultat = toolRegistry.execute(toolName, args, currentUserId);
            } catch (Exception e) {
                log.error("[Rafik] erreur dans l'outil {}", toolName, e);
                resultat = Map.of("erreur", "L'outil a échoué : "
                        + (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()));
            }
            log.info("[Rafik] outil {} : {} ms", toolName, System.currentTimeMillis() - debutOutil);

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

    // ─────────────────────────── Persistance / construction de l'historique ───────────────────────────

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

        List<Assistantmessage> historique =
                messageRepository.findByConversationIdOrderByDateEnvoiAsc(conversation.getId());

        // Seuls les derniers messages sont envoyés au modèle (plus rapide, moins cher).
        // La base de données garde toute la conversation.
        if (historique.size() > MAX_HISTORY_MESSAGES) {
            historique = historique.subList(historique.size() - MAX_HISTORY_MESSAGES, historique.size());
        }
        // L'historique envoyé doit commencer par un message USER (pas un résultat d'outil orphelin
        // ni une réponse sans question).
        int debut = 0;
        while (debut < historique.size() && historique.get(debut).getRole() != Assistantmessage.RoleMessage.USER) {
            debut++;
        }
        historique = historique.subList(debut, historique.size());

        for (Assistantmessage m : historique) {
            // Les anciens résultats d'outils ne sont pas renvoyés au modèle : la base ne garde pas
            // le functionCall correspondant (Gemini refuse un functionResponse orphelin), et la réponse
            // texte de Rafik qui suit résume déjà le résultat. Ça allège aussi la requête.
            if (m.getRole() == Assistantmessage.RoleMessage.TOOL) {
                continue;
            }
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
                .limit(MAX_CONVERSATIONS_LISTEES)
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
    // ─────────────────────────── Gestion des conversations ───────────────────────────



    /** Récupère la conversation et vérifie qu'elle appartient bien à l'utilisateur connecté. */
    private Assistantconversation recupererConversationDe(String email, Long conversationId) {
        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));

        Assistantconversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new RuntimeException("Conversation introuvable."));

        if (conversation.getUtilisateur() == null
                || !conversation.getUtilisateur().getId().equals(utilisateur.getId())) {
            throw new RuntimeException("Cette conversation ne t'appartient pas.");
        }
        return conversation;
    }

    @Transactional
    public void supprimerConversation(String email, Long conversationId) {
        Assistantconversation conversation = recupererConversationDe(email, conversationId);

        // Annule les actions sensibles encore en attente pour cette conversation
        pendingActions.values().removeIf(p -> p.conversationId().equals(conversationId));

        messageRepository.deleteByConversationId(conversationId);
        conversationRepository.delete(conversation);
    }

    @Transactional
    public AssistantConversationResumeDto renommerConversation(String email, Long conversationId, String nouveauTitre) {
        Assistantconversation conversation = recupererConversationDe(email, conversationId);

        String titre = nouveauTitre == null ? "" : nouveauTitre.trim();
        if (titre.isEmpty()) {
            throw new RuntimeException("Le titre ne peut pas être vide.");
        }
        if (titre.length() > TITRE_MAX_LENGTH) {
            throw new RuntimeException("Le titre est trop long (maximum " + TITRE_MAX_LENGTH + " caractères).");
        }

        conversation.setTitre(titre);
        conversationRepository.save(conversation);
        return new AssistantConversationResumeDto(conversation.getId(), conversation.getTitre());
    }
}