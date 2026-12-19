package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.DTO.AppelDto;
import com.firstapp.courvoiturage.book.entity.*;
import com.firstapp.courvoiturage.book.repository.AppelRepository;
import com.firstapp.courvoiturage.book.repository.MessageRepository;
import com.firstapp.courvoiturage.book.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * "Sonnerie" des appels vocaux / vidéo.
 * Le son et la vidéo passent par Agora ; ici on gère seulement l'état de l'appel,
 * que les deux navigateurs consultent toutes les 2-3 secondes (pas de WebSocket).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppelService {

    private static final int SONNERIE_MAX_SECONDES = 40;
    private static final int APPEL_MAX_HEURES = 4;
    private static final List<StatutAppel> ACTIFS = List.of(StatutAppel.SONNE, StatutAppel.EN_COURS);

    private final AppelRepository appelRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final MessageRepository messageRepository;
    private final NotificationService notificationService;
    private final BlacklistService blacklistService;
    private final AgoraTokenService agoraTokenService;
    private final TempsReelService tempsReel;
    private final MessageService messageService;
    private final WebPushService webPushService;

    // ── 1. L'appelant lance l'appel ──
    @Transactional
    public AppelDto demarrer(Utilisateur moi, Long destinataireId, TypeAppel type) {
        if (!agoraTokenService.estConfigure()) {
            throw new IllegalStateException("Les appels ne sont pas encore configurés sur le serveur (Agora).");
        }
        if (destinataireId == null || destinataireId.equals(moi.getId())) {
            throw new RuntimeException("Destinataire invalide.");
        }
        Utilisateur destinataire = utilisateurRepository.findById(destinataireId)
                .orElseThrow(() -> new RuntimeException("Destinataire introuvable."));

        if (!sontAmis(moi, destinataire)) {
            throw new RuntimeException("Vous ne pouvez appeler que vos amis.");
        }
        if (blacklistService.estBloqueDansUnSens(moi.getId(), destinataire.getId())) {
            throw new RuntimeException("Impossible d'appeler cet utilisateur.");
        }

        expirerAppels();

        // Un ancien appel resté ouvert chez moi (onglet fermé...) est clôturé
        for (Appel ancien : appelRepository.findActifsDe(moi.getId(), ACTIFS)) {
            cloturer(ancien, ancien.getStatut() == StatutAppel.SONNE ? StatutAppel.MANQUE : StatutAppel.TERMINE);
        }
        if (!appelRepository.findActifsDe(destinataire.getId(), ACTIFS).isEmpty()) {
            throw new RuntimeException(destinataire.getPrenom() + " est déjà en communication.");
        }

        Appel appel = new Appel();
        appel.setAppelant(moi);
        appel.setDestinataire(destinataire);
        appel.setType(type == null ? TypeAppel.AUDIO : type);
        appel.setStatut(StatutAppel.SONNE);
        appel.setCanal("appel-" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        appel.setDateCreation(LocalDateTime.now());

        Appel enregistre = appelRepository.save(appel);
        // Le destinataire est prévenu tout de suite (sonnerie sur toutes les pages)
        tempsReel.envoyer(destinataire.getId(), "appel", versDto(enregistre, null));
        webPushService.envoyerSiHorsLigne(destinataire.getId(),
                enregistre.getType() == TypeAppel.VIDEO ? "🎥 Appel vidéo entrant" : "📞 Appel entrant",
                moi.getPrenom() + " " + moi.getNom() + " vous appelle. Ouvrez Courvoiturage pour répondre.",
                "/messanger");
        return versDto(enregistre, moi);
    }

    // ── 2. Le destinataire vérifie s'il a un appel entrant ──
    @Transactional
    public AppelDto appelEntrant(Utilisateur moi) {
        expirerAppels();
        return appelRepository
                .findFirstByDestinataireIdAndStatutOrderByDateCreationDesc(moi.getId(), StatutAppel.SONNE)
                .map(a -> versDto(a, null))
                .orElse(null);
    }

    // ── 3. État d'un appel (l'appelant attend que l'autre décroche) ──
    @Transactional
    public AppelDto etat(Utilisateur moi, Long appelId) {
        expirerAppels();
        return versDto(chargerPourParticipant(appelId, moi), null);
    }

    // ── 4. Décrocher ──
    @Transactional
    public AppelDto accepter(Utilisateur moi, Long appelId) {
        Appel appel = chargerPourParticipant(appelId, moi);
        if (!appel.getDestinataire().getId().equals(moi.getId())) {
            throw new RuntimeException("Seul le destinataire peut décrocher.");
        }
        if (appel.getStatut() != StatutAppel.SONNE) {
            throw new RuntimeException("Cet appel n'est plus disponible.");
        }
        appel.setStatut(StatutAppel.EN_COURS);
        appel.setDateReponse(LocalDateTime.now());
        Appel enregistre = appelRepository.save(appel);
        tempsReel.envoyer(enregistre.getAppelant().getId(), "appel", versDto(enregistre, null));
        return versDto(enregistre, moi);
    }

    // ── 5. Refuser ──
    @Transactional
    public AppelDto refuser(Utilisateur moi, Long appelId) {
        Appel appel = chargerPourParticipant(appelId, moi);
        if (appel.getStatut() == StatutAppel.SONNE) {
            cloturer(appel, StatutAppel.REFUSE);
        }
        return versDto(appel, null);
    }

    // ── 6. Raccrocher (n'importe lequel des deux) ──
    @Transactional
    public AppelDto terminer(Utilisateur moi, Long appelId) {
        Appel appel = chargerPourParticipant(appelId, moi);
        if (appel.getStatut() == StatutAppel.SONNE) {
            boolean jeSuisAppelant = appel.getAppelant().getId().equals(moi.getId());
            cloturer(appel, jeSuisAppelant ? StatutAppel.MANQUE : StatutAppel.REFUSE);
        } else if (appel.getStatut() == StatutAppel.EN_COURS) {
            cloturer(appel, StatutAppel.TERMINE);
        }
        return versDto(appel, null);
    }

    // ── Nettoyage : sonneries trop longues, appels oubliés ──
    @Scheduled(fixedDelay = 15000)
    @Transactional
    public void expirerAppels() {
        LocalDateTime maintenant = LocalDateTime.now();
        for (Appel a : appelRepository.findByStatutAndDateCreationBefore(
                StatutAppel.SONNE, maintenant.minusSeconds(SONNERIE_MAX_SECONDES))) {
            cloturer(a, StatutAppel.MANQUE);
        }
        for (Appel a : appelRepository.findByStatutAndDateReponseBefore(
                StatutAppel.EN_COURS, maintenant.minusHours(APPEL_MAX_HEURES))) {
            cloturer(a, StatutAppel.TERMINE);
        }
    }

    // ─────────────────────────── outils ───────────────────────────

    private void cloturer(Appel appel, StatutAppel statutFinal) {
        appel.setStatut(statutFinal);
        appel.setDateFin(LocalDateTime.now());
        appelRepository.save(appel);
        ajouterTraceDansConversation(appel);
        AppelDto fin = versDto(appel, null);
        tempsReel.envoyerAPlusieurs(List.of(appel.getAppelant().getId(), appel.getDestinataire().getId()), "appel", fin);
    }

    /** Ajoute une ligne "📞 Appel vocal · 2:31" / "📵 Appel manqué" dans la conversation. */
    private void ajouterTraceDansConversation(Appel appel) {
        boolean video = appel.getType() == TypeAppel.VIDEO;
        String nomType = video ? "Appel vidéo" : "Appel vocal";
        String contenu;
        Integer duree = null;
        boolean manque = false;

        switch (appel.getStatut()) {
            case TERMINE -> {
                long secondes = appel.getDateReponse() == null ? 0
                        : Duration.between(appel.getDateReponse(), appel.getDateFin()).getSeconds();
                duree = (int) Math.max(0, secondes);
                contenu = (video ? "🎥 " : "📞 ") + nomType + " · " + formatDuree(duree);
            }
            case REFUSE -> contenu = "📵 " + nomType + " refusé";
            case MANQUE -> {
                contenu = "📵 " + nomType + " manqué";
                manque = true;
            }
            default -> {
                return;
            }
        }

        Message trace = new Message();
        trace.setExpediteur(appel.getAppelant());
        trace.setDestinataire(appel.getDestinataire());
        trace.setTypeMessage(TypeMessage.APPEL);
        trace.setContenu(contenu);
        trace.setDureeAudio(duree);
        trace.setDateEnvoi(LocalDateTime.now());
        trace.setEstLu(!manque); // un appel manqué compte comme message non lu
        Message traceEnregistree = messageRepository.save(trace);
        tempsReel.envoyerAPlusieurs(List.of(appel.getAppelant().getId(), appel.getDestinataire().getId()),
                "message", messageService.toDto(traceEnregistree));

        if (manque) {
            notificationService.creerNotification(
                    appel.getDestinataire(),
                    null,
                    TypeNotification.NOUVEAU_MESSAGE,
                    nomType + " manqué de " + appel.getAppelant().getPrenom() + " " + appel.getAppelant().getNom()
            );
        }
    }

    private Appel chargerPourParticipant(Long appelId, Utilisateur moi) {
        Appel appel = appelRepository.findById(appelId)
                .orElseThrow(() -> new RuntimeException("Appel introuvable."));
        boolean participant = appel.getAppelant().getId().equals(moi.getId())
                || appel.getDestinataire().getId().equals(moi.getId());
        if (!participant) {
            throw new RuntimeException("Appel introuvable.");
        }
        return appel;
    }

    private boolean sontAmis(Utilisateur a, Utilisateur b) {
        return a.getAmis().stream().anyMatch(u -> u.getId().equals(b.getId()))
                || b.getAmis().stream().anyMatch(u -> u.getId().equals(a.getId()));
    }

    /** pourJoindre != null : on ajoute le jeton Agora de cet utilisateur. */
    private AppelDto versDto(Appel a, Utilisateur pourJoindre) {
        AppelDto dto = new AppelDto();
        dto.setId(a.getId());
        dto.setType(a.getType());
        dto.setStatut(a.getStatut());
        dto.setAppelantId(a.getAppelant().getId());
        dto.setAppelantNom(a.getAppelant().getNom());
        dto.setAppelantPrenom(a.getAppelant().getPrenom());
        dto.setAppelantPhotoUrl(a.getAppelant().getPhotoUrl());
        dto.setDestinataireId(a.getDestinataire().getId());
        dto.setDestinataireNom(a.getDestinataire().getNom());
        dto.setDestinatairePrenom(a.getDestinataire().getPrenom());
        dto.setDestinatairePhotoUrl(a.getDestinataire().getPhotoUrl());
        dto.setDateCreation(a.getDateCreation());
        dto.setDateReponse(a.getDateReponse());
        dto.setDateFin(a.getDateFin());

        if (pourJoindre != null) {
            int uid = pourJoindre.getId().intValue();
            dto.setCanal(a.getCanal());
            dto.setAgoraAppId(agoraTokenService.getAppId());
            dto.setAgoraUid(uid);
            dto.setAgoraToken(agoraTokenService.genererJeton(a.getCanal(), uid));
        }
        return dto;
    }

    private static String formatDuree(int secondes) {
        return (secondes / 60) + ":" + String.format("%02d", secondes % 60);
    }
}
