package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.DTO.MediaMessageCreateDto;
import com.firstapp.courvoiturage.book.DTO.MessageGroupeCreateDto;
import com.firstapp.courvoiturage.book.DTO.MessageGroupeDto;
import com.firstapp.courvoiturage.book.entity.Groupe;
import com.firstapp.courvoiturage.book.entity.MessageGroupe;
import com.firstapp.courvoiturage.book.entity.TypeMessage;
import com.firstapp.courvoiturage.book.entity.Utilisateur;
import com.firstapp.courvoiturage.book.repository.GroupeRepository;
import com.firstapp.courvoiturage.book.repository.MessageGroupeRepository;
import com.firstapp.courvoiturage.book.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class MessageGroupeService {

    private final MessageGroupeRepository messageGroupeRepository;
    private final GroupeRepository groupeRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final AudioStorageService audioStorageService;
    private final CloudinaryService cloudinaryService;
    private final TempsReelService tempsReel;

    @Transactional
    public MessageGroupeDto envoyerMessage(MessageGroupeCreateDto dto) {
        Groupe groupe = groupeRepository.findById(dto.getGroupeId())
                .orElseThrow(() -> new RuntimeException("Groupe introuvable."));

        Utilisateur auteur = utilisateurRepository.findById(dto.getAuteurId())
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));

        // Sécurité : seul un membre (ou l'admin) du groupe peut écrire dedans
        boolean estMembre = groupe.getMembres().stream().anyMatch(m -> m.getId().equals(auteur.getId()));
        boolean estAdmin = groupe.getAdmin().getId().equals(auteur.getId());
        if (!estMembre && !estAdmin) {
            throw new RuntimeException("Vous ne faites pas partie de ce groupe.");
        }

        MessageGroupe message = new MessageGroupe();
        message.setGroupe(groupe);
        message.setAuteur(auteur);
        message.setContenu(dto.getContenu());
        message.setDateEnvoi(LocalDateTime.now());

        MessageGroupe saved = messageGroupeRepository.save(message);
        return publier(groupe, toDto(saved));
    }

    @Transactional(readOnly = true)
    public List<MessageGroupeDto> getMessagesDuGroupePourMembre(Long groupeId, Long utilisateurId) {
        Groupe groupe = groupeRepository.findById(groupeId)
                .orElseThrow(() -> new RuntimeException("Groupe introuvable."));
        boolean estMembre = groupe.getMembres().stream().anyMatch(m -> m.getId().equals(utilisateurId));
        boolean estAdmin = groupe.getAdmin() != null && groupe.getAdmin().getId().equals(utilisateurId);
        if (!estMembre && !estAdmin) {
            throw new RuntimeException("Vous ne faites pas partie de ce groupe.");
        }
        return getMessagesDuGroupe(groupeId);
    }

    public List<MessageGroupeDto> getMessagesDuGroupe(Long groupeId) {
        return messageGroupeRepository.findByGroupeIdOrderByDateEnvoiAsc(groupeId).stream()
                .map(this::toDto)
                .toList();
    }
    private MessageGroupeDto toDto(MessageGroupe m) {
        return new MessageGroupeDto(
                m.getId(),
                m.getContenu(),
                m.getDateEnvoi(),
                m.getAuteur().getId(),
                m.getAuteur().getNom(),
                m.getAuteur().getPrenom(),
                m.getAuteur().getPhotoUrl(),
                m.getTypeMessage(),
                m.getAudioUrl(),
                m.getDureeAudio(),
                m.getMediaUrl()
        );
    }


    @Transactional
    public MessageGroupeDto envoyerMessageVocal(Long groupeId, Long auteurId, MultipartFile audio, Integer dureeAudio) {
        Groupe groupe = groupeRepository.findById(groupeId)
                .orElseThrow(() -> new RuntimeException("Groupe introuvable."));

        Utilisateur auteur = utilisateurRepository.findById(auteurId)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));

        boolean estMembre = groupe.getMembres().stream().anyMatch(m -> m.getId().equals(auteur.getId()));
        boolean estAdmin = groupe.getAdmin().getId().equals(auteur.getId());
        if (!estMembre && !estAdmin) {
            throw new RuntimeException("Vous ne faites pas partie de ce groupe.");
        }

        String urlAudio = audioStorageService.enregistrerFichierAudio(audio);

        MessageGroupe message = new MessageGroupe();
        message.setGroupe(groupe);
        message.setAuteur(auteur);
        message.setTypeMessage(TypeMessage.VOCAL);
        message.setAudioUrl(urlAudio);
        message.setDureeAudio(dureeAudio);
        message.setContenu("🎤 Message vocal");
        message.setDateEnvoi(LocalDateTime.now());

        MessageGroupe saved = messageGroupeRepository.save(message);
        return publier(groupe, toDto(saved));
    }

    // ── PHOTOS / VIDÉOS (Cloudinary) ──
    @Transactional
    public MessageGroupeDto envoyerMessageMedia(Long auteurId, MediaMessageCreateDto dto) {
        if (dto.getGroupeId() == null) {
            throw new RuntimeException("Groupe manquant.");
        }
        TypeMessage type = dto.getTypeMessage();
        if (type != TypeMessage.IMAGE && type != TypeMessage.VIDEO) {
            throw new RuntimeException("Type de média invalide (IMAGE ou VIDEO).");
        }
        cloudinaryService.verifierUrl(dto.getMediaUrl());

        Groupe groupe = groupeRepository.findById(dto.getGroupeId())
                .orElseThrow(() -> new RuntimeException("Groupe introuvable."));
        Utilisateur auteur = utilisateurRepository.findById(auteurId)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));

        boolean estMembre = groupe.getMembres().stream().anyMatch(m -> m.getId().equals(auteur.getId()));
        boolean estAdmin = groupe.getAdmin().getId().equals(auteur.getId());
        if (!estMembre && !estAdmin) {
            throw new RuntimeException("Vous ne faites pas partie de ce groupe.");
        }

        String libelle = type == TypeMessage.IMAGE ? "📷 Photo" : "🎬 Vidéo";
        String legende = dto.getLegende() == null ? "" : dto.getLegende().trim();
        if (legende.length() > 500) legende = legende.substring(0, 500);

        MessageGroupe message = new MessageGroupe();
        message.setGroupe(groupe);
        message.setAuteur(auteur);
        message.setTypeMessage(type);
        message.setMediaUrl(dto.getMediaUrl());
        message.setDureeAudio(dto.getDureeMedia());
        message.setContenu(legende.isEmpty() ? libelle : legende);
        message.setDateEnvoi(LocalDateTime.now());

        MessageGroupe saved = messageGroupeRepository.save(message);
        return publier(groupe, toDto(saved));
    }

    /** Envoie le nouveau message du groupe en temps réel à tous les membres et à l'admin. */
    private MessageGroupeDto publier(Groupe groupe, MessageGroupeDto dto) {
        List<Long> ids = new ArrayList<>();
        groupe.getMembres().forEach(m -> ids.add(m.getId()));
        if (groupe.getAdmin() != null) ids.add(groupe.getAdmin().getId());
        tempsReel.envoyerAPlusieurs(ids, "message-groupe", Map.of("groupeId", groupe.getId(), "message", dto));
        return dto;
    }
}
