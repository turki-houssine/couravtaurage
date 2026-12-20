package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.DTO.ConversationDto;
import com.firstapp.courvoiturage.book.DTO.MediaMessageCreateDto;
import com.firstapp.courvoiturage.book.DTO.MessageCreateDto;
import com.firstapp.courvoiturage.book.DTO.MessageDto;
import com.firstapp.courvoiturage.book.DTO.MessageUpdateDto;
import com.firstapp.courvoiturage.book.DTO.ReactionDto;
import com.firstapp.courvoiturage.book.entity.ReactionMessage;
import com.firstapp.courvoiturage.book.repository.ReactionMessageRepository;
import com.firstapp.courvoiturage.book.entity.Message;
import com.firstapp.courvoiturage.book.entity.TypeMessage;
import com.firstapp.courvoiturage.book.entity.TypeNotification;
import com.firstapp.courvoiturage.book.entity.Utilisateur;
import com.firstapp.courvoiturage.book.repository.MessageRepository;
import com.firstapp.courvoiturage.book.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class MessageService {

    private final MessageRepository messageRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final AudioStorageService audioStorageService;
    private final NotificationService notificationService; // 👈 nouveau
    private final CloudinaryService cloudinaryService;
    private final TempsReelService tempsReel;
    private final ReactionMessageRepository reactionRepository;

    private static final java.util.Set<String> EMOJIS_AUTORISES =
            java.util.Set.of("👍", "❤️", "😂", "😮", "😢", "🙏");

    private static final int TAILLE_PAGE_MAX = 100;

    @Transactional
    public MessageDto envoyerMessage(MessageCreateDto dto) {
        if (dto.getExpediteurId().equals(dto.getDestinataireId())) {
            throw new RuntimeException("Vous ne pouvez pas vous envoyer un message à vous-même.");
        }

        Utilisateur expediteur = utilisateurRepository.findById(dto.getExpediteurId())
                .orElseThrow(() -> new RuntimeException("Expéditeur introuvable."));

        Utilisateur destinataire = utilisateurRepository.findById(dto.getDestinataireId())
                .orElseThrow(() -> new RuntimeException("Destinataire introuvable."));

        Message message = new Message();
        message.setExpediteur(expediteur);
        message.setDestinataire(destinataire);
        message.setContenu(dto.getContenu());
        message.setDateEnvoi(LocalDateTime.now());
        message.setEstLu(false);
        appliquerReponse(message, dto.getReponseAId());

        Message saved = messageRepository.save(message);

        // 👇 nouveau — notification au destinataire
        notificationService.creerNotification(
                destinataire,
                null,
                TypeNotification.NOUVEAU_MESSAGE,
                "💬 " + expediteur.getPrenom() + " " + expediteur.getNom() + " : " + dto.getContenu()
        );

        return publier(toDto(saved));
    }

    // Historique complet d'une conversation entre 2 utilisateurs
    @Transactional
    public List<MessageDto> getConversation(Long userId1, Long userId2) {
        List<Message> messages = messageRepository.findConversation(userId1, userId2);

        marquerLusEtPrevenir(userId1, userId2);

        return avecReactions(messages);
    }

    // Liste des conversations : 2 requêtes seulement (dernier message par conversation + non lus),
    // au lieu de charger tous les messages puis 1 requête de comptage par conversation.
    public List<ConversationDto> getConversations(Long userId) {
        Map<Long, Long> nonLusParExpediteur = new HashMap<>();
        for (Object[] ligne : messageRepository.compterNonLusParExpediteur(userId)) {
            nonLusParExpediteur.put((Long) ligne[0], ((Number) ligne[1]).longValue());
        }

        Map<Long, ConversationDto> conversations = new LinkedHashMap<>();
        for (Message m : messageRepository.findDerniersMessagesParConversation(userId)) {
            boolean estExpediteur = m.getExpediteur().getId().equals(userId);
            Utilisateur autre = estExpediteur ? m.getDestinataire() : m.getExpediteur();
            if (conversations.containsKey(autre.getId())) continue;

            ConversationDto dto = new ConversationDto();
            dto.setUtilisateurId(autre.getId());
            dto.setNom(autre.getNom());
            dto.setPrenom(autre.getPrenom());
            dto.setPhotoUrl(autre.getPhotoUrl());
            dto.setDernierMessage(m.getContenu());
            dto.setDateDernierMessage(m.getDateEnvoi());
            dto.setDernierMessageDeMoi(estExpediteur);
            dto.setNombreNonLus(nonLusParExpediteur.getOrDefault(autre.getId(), 0L));
            conversations.put(autre.getId(), dto);
        }

        return new ArrayList<>(conversations.values());
    }

    // Une "page" de conversation : les N derniers messages (ou ceux avant avantId), du plus ancien au plus récent
    @Transactional
    public List<MessageDto> getConversationPage(Long userId1, Long userId2, int taille, Long avantId) {
        int n = Math.max(1, Math.min(taille, TAILLE_PAGE_MAX));
        List<Message> messages = avantId == null
                ? messageRepository.findConversationRecente(userId1, userId2, PageRequest.of(0, n))
                : messageRepository.findConversationAvant(userId1, userId2, avantId, PageRequest.of(0, n));

        if (avantId == null) {
            marquerLusEtPrevenir(userId1, userId2);
        }

        List<MessageDto> resultat = new ArrayList<>(avecReactions(messages));
        Collections.reverse(resultat); // du plus ancien au plus récent, comme avant
        return resultat;
    }

    @Transactional
    public void marquerCommeLus(Long lecteurId, Long autreId) {
        marquerLusEtPrevenir(lecteurId, autreId);
    }

    /** Passe en « lu » les messages reçus de autreId et prévient l'expéditeur (affichage « Vu »). */
    private void marquerLusEtPrevenir(Long lecteurId, Long autreId) {
        LocalDateTime maintenant = LocalDateTime.now();
        int nombre = messageRepository.marquerConversationCommeLue(lecteurId, autreId, maintenant);
        if (nombre > 0) {
            tempsReel.envoyer(autreId, "messages-lus", Map.of("lecteurId", lecteurId, "date", maintenant.toString()));
        }
    }

    // ── RÉPONSE À UN MESSAGE ──
    private void appliquerReponse(Message message, Long reponseAId) {
        if (reponseAId == null) return;
        messageRepository.findById(reponseAId).ifPresent(original -> {
            Long a = message.getExpediteur().getId();
            Long b = message.getDestinataire().getId();
            boolean memeConversation =
                    (original.getExpediteur().getId().equals(a) && original.getDestinataire().getId().equals(b))
                            || (original.getExpediteur().getId().equals(b) && original.getDestinataire().getId().equals(a));
            if (!memeConversation) return;
            String apercu = original.getContenu() == null ? "" : original.getContenu();
            if (apercu.length() > 120) apercu = apercu.substring(0, 117) + "…";
            message.setReponseAId(original.getId());
            message.setReponseApercu(apercu);
            message.setReponseAuteurPrenom(original.getExpediteur().getPrenom());
        });
    }

    // ── RÉACTIONS (👍 ❤️ 😂 …) ──
    @Transactional
    public List<ReactionDto> reagir(Long utilisateurId, Long messageId, String emoji) {
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new RuntimeException("Message introuvable."));
        Long exp = message.getExpediteur().getId();
        Long dest = message.getDestinataire().getId();
        if (!utilisateurId.equals(exp) && !utilisateurId.equals(dest)) {
            throw new RuntimeException("Message introuvable.");
        }
        if (emoji == null || !EMOJIS_AUTORISES.contains(emoji)) {
            throw new RuntimeException("Réaction non autorisée.");
        }

        var existante = reactionRepository.findByMessageIdAndUtilisateurId(messageId, utilisateurId);
        if (existante.isPresent() && existante.get().getEmoji().equals(emoji)) {
            reactionRepository.delete(existante.get()); // même emoji = on retire la réaction
        } else {
            ReactionMessage r = existante.orElseGet(ReactionMessage::new);
            r.setMessage(message);
            r.setUtilisateur(utilisateurRepository.getReferenceById(utilisateurId));
            r.setEmoji(emoji);
            r.setDate(LocalDateTime.now());
            reactionRepository.save(r);
        }
        reactionRepository.flush();

        List<ReactionDto> reactions = reactionRepository.findByMessageIdOrderByIdAsc(messageId).stream()
                .map(r -> new ReactionDto(r.getEmoji(), r.getUtilisateur().getId()))
                .toList();
        tempsReel.envoyerAPlusieurs(List.of(exp, dest), "reaction",
                Map.of("messageId", messageId, "reactions", reactions));
        return reactions;
    }

    // ── « EN TRAIN D'ÉCRIRE… » ──
    public void signalerEcriture(Long expediteurId, Long destinataireId) {
        if (destinataireId == null || destinataireId.equals(expediteurId)) return;
        tempsReel.envoyer(destinataireId, "ecriture", Map.of("expediteurId", expediteurId));
    }

    /** Convertit une liste de messages en DTO, avec leurs réactions chargées en une seule requête. */
    private List<MessageDto> avecReactions(List<Message> messages) {
        List<MessageDto> dtos = messages.stream().map(this::toDto).toList();
        if (dtos.isEmpty()) return dtos;
        Map<Long, List<ReactionDto>> parMessage = new HashMap<>();
        for (ReactionMessage r : reactionRepository.findByMessageIds(dtos.stream().map(MessageDto::getId).toList())) {
            parMessage.computeIfAbsent(r.getMessage().getId(), k -> new ArrayList<>())
                    .add(new ReactionDto(r.getEmoji(), r.getUtilisateur().getId()));
        }
        dtos.forEach(d -> d.setReactions(parMessage.getOrDefault(d.getId(), new ArrayList<>())));
        return dtos;
    }

    /** Envoie le nouveau message en temps réel aux deux personnes (tous leurs onglets). */
    private MessageDto publier(MessageDto dto) {
        tempsReel.envoyerAPlusieurs(List.of(dto.getDestinataireId(), dto.getExpediteurId()), "message", dto);
        return dto;
    }

    public long getTotalNonLus(Long userId) {
        return messageRepository.countByDestinataireIdAndEstLuFalse(userId);
    }

    public MessageDto toDto(Message m) {
        MessageDto d = new MessageDto();
        d.setId(m.getId());
        d.setContenu(m.getContenu());
        d.setDateEnvoi(m.getDateEnvoi());
        d.setEstLu(m.isEstLu());
        d.setExpediteurId(m.getExpediteur().getId());
        d.setExpediteurNom(m.getExpediteur().getNom());
        d.setExpediteurPrenom(m.getExpediteur().getPrenom());
        d.setDestinataireId(m.getDestinataire().getId());
        d.setDestinataireNom(m.getDestinataire().getNom());
        d.setDestinatairePrenom(m.getDestinataire().getPrenom());
        d.setTypeMessage(m.getTypeMessage());
        d.setAudioUrl(m.getAudioUrl());
        d.setDureeAudio(m.getDureeAudio());
        d.setMediaUrl(m.getMediaUrl());
        d.setDateLecture(m.getDateLecture());
        d.setReponseAId(m.getReponseAId());
        d.setReponseApercu(m.getReponseApercu());
        d.setReponseAuteurPrenom(m.getReponseAuteurPrenom());
        return d;
    }

    @Transactional
    public MessageDto modifierMessage(Long messageId, Long utilisateurId, MessageUpdateDto dto) {
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new RuntimeException("Message introuvable."));

        if (!message.getExpediteur().getId().equals(utilisateurId)) {
            throw new RuntimeException("Vous ne pouvez modifier que vos propres messages.");
        }

        message.setContenu(dto.getContenu());
        Message saved = messageRepository.save(message);

        MessageDto resultat = toDto(saved);
        tempsReel.envoyerAPlusieurs(List.of(resultat.getExpediteurId(), resultat.getDestinataireId()),
                "message-modifie", resultat);
        return resultat;
    }

    @Transactional
    public void supprimerMessage(Long messageId, Long utilisateurId) {
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new RuntimeException("Message introuvable."));

        if (!message.getExpediteur().getId().equals(utilisateurId)) {
            throw new RuntimeException("Vous ne pouvez supprimer que vos propres messages.");
        }

        Long expediteurId = message.getExpediteur().getId();
        Long destinataireId = message.getDestinataire().getId();
        messageRepository.delete(message);

        tempsReel.envoyerAPlusieurs(List.of(expediteurId, destinataireId), "message-supprime",
                Map.of("id", messageId, "expediteurId", expediteurId, "destinataireId", destinataireId));
    }

    public List<ConversationDto> rechercherConversations(Long userId, String motCle) {
        List<ConversationDto> conversations = getConversations(userId);

        if (motCle == null || motCle.isBlank()) {
            return conversations;
        }

        String motCleNormalise = motCle.trim().toLowerCase();

        return conversations.stream()
                .filter(c ->
                        (c.getNom() != null && c.getNom().toLowerCase().contains(motCleNormalise)) ||
                                (c.getPrenom() != null && c.getPrenom().toLowerCase().contains(motCleNormalise)) ||
                                (c.getDernierMessage() != null && c.getDernierMessage().toLowerCase().contains(motCleNormalise))
                )
                .toList();
    }

    @Transactional
    public MessageDto envoyerMessageVocal(Long expediteurId, Long destinataireId, MultipartFile audio, Integer dureeAudio) {
        if (expediteurId.equals(destinataireId)) {
            throw new RuntimeException("Vous ne pouvez pas vous envoyer un message à vous-même.");
        }

        Utilisateur expediteur = utilisateurRepository.findById(expediteurId)
                .orElseThrow(() -> new RuntimeException("Expéditeur introuvable."));
        Utilisateur destinataire = utilisateurRepository.findById(destinataireId)
                .orElseThrow(() -> new RuntimeException("Destinataire introuvable."));

        String urlAudio = audioStorageService.enregistrerFichierAudio(audio);

        Message message = new Message();
        message.setExpediteur(expediteur);
        message.setDestinataire(destinataire);
        message.setTypeMessage(TypeMessage.VOCAL);
        message.setAudioUrl(urlAudio);
        message.setDureeAudio(dureeAudio);
        message.setContenu("🎤 Message vocal");
        message.setDateEnvoi(LocalDateTime.now());
        message.setEstLu(false);

        Message saved = messageRepository.save(message);

        // 👇 nouveau — notification au destinataire (cas audio)
        notificationService.creerNotification(
                destinataire,
                null,
                TypeNotification.NOUVEAU_MESSAGE,
                "🎤 " + expediteur.getPrenom() + " " + expediteur.getNom() + " vous a envoyé un message vocal"
                        + (dureeAudio != null && dureeAudio > 0
                        ? String.format(" (%d:%02d)", dureeAudio / 60, dureeAudio % 60) : "")
                        + ". Touchez pour l'écouter."
        );

        return publier(toDto(saved));
    }

    // ── PHOTOS / VIDÉOS (Cloudinary) ──
    @Transactional
    public MessageDto envoyerMessageMedia(Long expediteurId, MediaMessageCreateDto dto) {
        if (dto.getDestinataireId() == null) {
            throw new RuntimeException("Destinataire manquant.");
        }
        if (expediteurId.equals(dto.getDestinataireId())) {
            throw new RuntimeException("Vous ne pouvez pas vous envoyer un message à vous-même.");
        }
        TypeMessage type = dto.getTypeMessage();
        if (type != TypeMessage.IMAGE && type != TypeMessage.VIDEO) {
            throw new RuntimeException("Type de média invalide (IMAGE ou VIDEO).");
        }
        cloudinaryService.verifierUrl(dto.getMediaUrl());

        Utilisateur expediteur = utilisateurRepository.findById(expediteurId)
                .orElseThrow(() -> new RuntimeException("Expéditeur introuvable."));
        Utilisateur destinataire = utilisateurRepository.findById(dto.getDestinataireId())
                .orElseThrow(() -> new RuntimeException("Destinataire introuvable."));

        String libelle = type == TypeMessage.IMAGE ? "📷 Photo" : "🎬 Vidéo";
        String legende = dto.getLegende() == null ? "" : dto.getLegende().trim();
        if (legende.length() > 200) legende = legende.substring(0, 200);

        Message message = new Message();
        message.setExpediteur(expediteur);
        message.setDestinataire(destinataire);
        message.setTypeMessage(type);
        message.setMediaUrl(dto.getMediaUrl());
        message.setDureeAudio(dto.getDureeMedia());
        message.setContenu(legende.isEmpty() ? libelle : legende);
        message.setDateEnvoi(LocalDateTime.now());
        message.setEstLu(false);

        Message saved = messageRepository.save(message);

        notificationService.creerNotification(
                destinataire,
                null,
                TypeNotification.NOUVEAU_MESSAGE,
                (type == TypeMessage.IMAGE ? "📷 " : "🎬 ") + expediteur.getPrenom() + " " + expediteur.getNom()
                        + " vous a envoyé " + (type == TypeMessage.IMAGE ? "une photo" : "une vidéo")
        );

        return publier(toDto(saved));
    }
}
