package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.DTO.ConversationDto;
import com.firstapp.courvoiturage.book.DTO.MediaMessageCreateDto;
import com.firstapp.courvoiturage.book.DTO.MessageCreateDto;
import com.firstapp.courvoiturage.book.DTO.MessageDto;
import com.firstapp.courvoiturage.book.DTO.MessageUpdateDto;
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

        Message saved = messageRepository.save(message);

        // 👇 nouveau — notification au destinataire
        notificationService.creerNotification(
                destinataire,
                null,
                TypeNotification.NOUVEAU_MESSAGE,
                expediteur.getPrenom() + " " + expediteur.getNom() + " vous a envoyé un message : " + dto.getContenu()
        );

        return publier(toDto(saved));
    }

    // Historique complet d'une conversation entre 2 utilisateurs
    @Transactional
    public List<MessageDto> getConversation(Long userId1, Long userId2) {
        List<Message> messages = messageRepository.findConversation(userId1, userId2);

        messageRepository.marquerConversationCommeLue(userId1, userId2);

        return messages.stream().map(this::toDto).toList();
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
            messageRepository.marquerConversationCommeLue(userId1, userId2);
        }

        List<MessageDto> resultat = new ArrayList<>(messages.stream().map(this::toDto).toList());
        Collections.reverse(resultat); // du plus ancien au plus récent, comme avant
        return resultat;
    }

    @Transactional
    public void marquerCommeLus(Long lecteurId, Long autreId) {
        messageRepository.marquerConversationCommeLue(lecteurId, autreId);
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
        return new MessageDto(
                m.getId(),
                m.getContenu(),
                m.getDateEnvoi(),
                m.isEstLu(),
                m.getExpediteur().getId(),
                m.getExpediteur().getNom(),
                m.getExpediteur().getPrenom(),
                m.getDestinataire().getId(),
                m.getDestinataire().getNom(),
                m.getDestinataire().getPrenom(),
                m.getTypeMessage(),
                m.getAudioUrl(),
                m.getDureeAudio(),
                m.getMediaUrl()
        );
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
                expediteur.getPrenom() + " " + expediteur.getNom() + " vous a envoyé un message vocal"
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
                expediteur.getPrenom() + " " + expediteur.getNom() + " vous a envoyé "
                        + (type == TypeMessage.IMAGE ? "une photo" : "une vidéo")
        );

        return publier(toDto(saved));
    }
}
