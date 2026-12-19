package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.DTO.AssistantBoostDto;
import com.firstapp.courvoiturage.book.entity.AssistantBoostAchat;
import com.firstapp.courvoiturage.book.entity.AssistantBoostOffre;
import com.firstapp.courvoiturage.book.entity.AssistantCredit;
import com.firstapp.courvoiturage.book.entity.Assistantmessage;
import com.firstapp.courvoiturage.book.entity.Utilisateur;
import com.firstapp.courvoiturage.book.repository.AssistantBoostAchatRepository;
import com.firstapp.courvoiturage.book.repository.AssistantBoostOffreRepository;
import com.firstapp.courvoiturage.book.repository.Assistantcreditrepository;
import com.firstapp.courvoiturage.book.repository.Assistantmessagerepository;
import com.firstapp.courvoiturage.book.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@Service
@RequiredArgsConstructor
public class AssistantBoostService {

    private static final ZoneId ZONE = ZoneId.systemDefault();

    private final AssistantBoostOffreRepository offreRepository;
    private final AssistantBoostAchatRepository achatRepository;
    private final Assistantcreditrepository creditRepository;
    private final Assistantmessagerepository messageRepository;
    private final UtilisateurRepository utilisateurRepository;

    // ── Réglages (application.properties) ──
    @Value("${assistant.limit.daily:30}")
    private int limiteParJour;

    @Value("${assistant.boost.messages-par-pack:10}")
    private int messagesParPack;

    /** Prix d'un pack de +10 messages AVANT réduction. */
    @Value("${assistant.boost.prix-pack-base:2.00}")
    private BigDecimal prixPackBase;

    @Value("${assistant.boost.duree-offre-heures:5}")
    private int dureeOffreHeures;

    @Value("${assistant.boost.reduction-min:1}")
    private int reductionMin;

    @Value("${assistant.boost.reduction-max:80}")
    private int reductionMax;

    @Value("${assistant.boost.max-packs-par-achat:10}")
    private int maxPacksParAchat;

    /**
     * true = l'achat est validé tout de suite, SANS vrai paiement (pour tester).
     * À laisser à false en production tant que le paiement (Konnect) n'est pas branché.
     */
    @Value("${assistant.boost.paiement-simule:false}")
    private boolean paiementSimule;

    // ─────────────────────────── Offre du moment ───────────────────────────

    /**
     * Renvoie l'offre de la fenêtre de 5 h en cours, en la créant (réduction aléatoire 1..80 %)
     * si personne ne l'a encore demandée. Pas de @Transactional ici : si deux requêtes créent
     * la même offre en même temps, la contrainte d'unicité refuse la 2e et on relit la 1re.
     */
    public AssistantBoostOffre offreCourante() {
        long dureeSecondes = dureeOffreHeures * 3600L;
        long slot = Instant.now().getEpochSecond() / dureeSecondes;

        return offreRepository.findBySlot(slot).orElseGet(() -> {
            AssistantBoostOffre offre = new AssistantBoostOffre();
            offre.setSlot(slot);
            offre.setPourcentageReduction(ThreadLocalRandom.current().nextInt(reductionMin, reductionMax + 1));
            offre.setDebut(LocalDateTime.ofInstant(Instant.ofEpochSecond(slot * dureeSecondes), ZONE));
            offre.setFin(LocalDateTime.ofInstant(Instant.ofEpochSecond((slot + 1) * dureeSecondes), ZONE));
            try {
                return offreRepository.saveAndFlush(offre);
            } catch (DataIntegrityViolationException e) {
                return offreRepository.findBySlot(slot).orElseThrow();
            }
        });
    }

    // ─────────────────────────── Infos pour la page ───────────────────────────

    public AssistantBoostDto.Infos infos(String email) {
        Utilisateur utilisateur = trouverUtilisateur(email);
        return new AssistantBoostDto.Infos(
                versDto(offreCourante()),
                messagesParPack,
                maxPacksParAchat,
                quota(utilisateur.getId()));
    }

    public AssistantBoostDto.Quota quota(Long userId) {
        long utilises = messageRepository.compterMessagesDepuis(
                userId, Assistantmessage.RoleMessage.USER, LocalDate.now().atStartOfDay());
        int bonus = soldeBonus(userId);
        int gratuitsRestants = (int) Math.max(0, limiteParJour - utilises);
        long secondesAvantReset = Math.max(0, Duration.between(
                LocalDateTime.now(), LocalDate.now().plusDays(1).atStartOfDay()).getSeconds());

        return new AssistantBoostDto.Quota(
                limiteParJour,
                Math.min(utilises, limiteParJour), // reste <= limite pour que la barre ne dépasse pas 100 %
                bonus,
                gratuitsRestants + bonus,
                secondesAvantReset);
    }

    // ─────────────────────────── Achat ───────────────────────────

    /**
     * Le prix est TOUJOURS recalculé ici à partir de l'offre en cours : le client n'envoie jamais
     * de montant. S'il envoie l'id de l'offre qu'il voit et qu'elle a changé entre-temps (la
     * réduction tourne toutes les 5 h), on refuse avec 409 pour qu'il revoie le nouveau prix.
     */
    @Transactional
    public AssistantBoostDto.AchatReponse acheter(String email, Long offreIdVue, Integer nombrePacksDemande) {
        Utilisateur utilisateur = trouverUtilisateur(email);

        int packs = nombrePacksDemande == null ? 1 : nombrePacksDemande;
        if (packs < 1 || packs > maxPacksParAchat) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Le nombre de packs doit être compris entre 1 et " + maxPacksParAchat + ".");
        }

        if (!paiementSimule) {
            throw new ResponseStatusException(HttpStatus.NOT_IMPLEMENTED,
                    "Le paiement en ligne n'est pas encore configuré.");
        }

        AssistantBoostOffre offre = offreCourante();
        if (offreIdVue != null && !offreIdVue.equals(offre.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "L'offre a changé, recharge la page pour voir le nouveau prix.");
        }

        BigDecimal prixUnitaireReduit = prixPackReduit(offre.getPourcentageReduction());

        AssistantBoostAchat achat = new AssistantBoostAchat();
        achat.setUtilisateurId(utilisateur.getId());
        achat.setOffreId(offre.getId());
        achat.setNombrePacks(packs);
        achat.setMessagesCredites(packs * messagesParPack);
        achat.setPrixBase(prixPackBase.multiply(BigDecimal.valueOf(packs)).setScale(2, RoundingMode.HALF_UP));
        achat.setPourcentageReduction(offre.getPourcentageReduction());
        achat.setPrixPaye(prixUnitaireReduit.multiply(BigDecimal.valueOf(packs)));
        achat.setStatut(AssistantBoostAchat.Statut.EN_ATTENTE);
        achat.setReferencePaiement("SIMULE-" + UUID.randomUUID());
        achat = achatRepository.save(achat);

        // Plus tard avec Konnect : on s'arrête ici, on renvoie l'URL de paiement,
        // et c'est le webhook / la vérification de paiement qui appellera confirmerPaiement().
        achat = confirmerPaiement(achat.getId());

        return new AssistantBoostDto.AchatReponse(
                achat.getId(),
                achat.getStatut().name(),
                achat.getMessagesCredites(),
                achat.getPrixPaye(),
                achat.getPourcentageReduction(),
                soldeBonus(utilisateur.getId()),
                null);
    }

    /**
     * Marque l'achat comme payé et crédite les messages. Idempotent : appelé deux fois
     * (webhook + retour navigateur), il ne crédite qu'une seule fois.
     */
    @Transactional
    public AssistantBoostAchat confirmerPaiement(Long achatId) {
        AssistantBoostAchat achat = achatRepository.findByIdForUpdate(achatId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Achat introuvable."));

        if (achat.getStatut() != AssistantBoostAchat.Statut.EN_ATTENTE) {
            return achat;
        }

        achat.setStatut(AssistantBoostAchat.Statut.PAYE);
        crediter(achat.getUtilisateurId(), achat.getMessagesCredites());
        log.info("[Boost] achat {} payé : +{} messages pour l'utilisateur {}",
                achat.getId(), achat.getMessagesCredites(), achat.getUtilisateurId());
        return achatRepository.save(achat);
    }

    // ─────────────────────────── Crédit de messages ───────────────────────────

    public int soldeBonus(Long userId) {
        return creditRepository.findByUtilisateurId(userId).map(AssistantCredit::getSolde).orElse(0);
    }

    /** Utilisé par AssistantService quand les messages gratuits du jour sont épuisés. */
    @Transactional
    public boolean consommerUnCredit(Long userId) {
        return creditRepository.consommerUn(userId) > 0;
    }

    private void crediter(Long userId, int n) {
        if (creditRepository.ajouter(userId, n) == 0) {
            creditRepository.save(new AssistantCredit(userId, n));
        }
    }

    // ─────────────────────────── Aides ───────────────────────────

    private Utilisateur trouverUtilisateur(String email) {
        return utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Utilisateur introuvable."));
    }

    private BigDecimal prixPackReduit(int pourcentage) {
        return prixPackBase
                .multiply(BigDecimal.valueOf(100L - pourcentage))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    private AssistantBoostDto.Offre versDto(AssistantBoostOffre offre) {
        BigDecimal base = prixPackBase.setScale(2, RoundingMode.HALF_UP);
        BigDecimal reduit = prixPackReduit(offre.getPourcentageReduction());
        BigDecimal nbMessages = BigDecimal.valueOf(messagesParPack);
        long finEpoch = (offre.getSlot() + 1) * dureeOffreHeures * 3600L;
        long secondesRestantes = Math.max(0, finEpoch - Instant.now().getEpochSecond());

        return new AssistantBoostDto.Offre(
                offre.getId(),
                offre.getPourcentageReduction(),
                base,
                reduit,
                base.divide(nbMessages, 2, RoundingMode.HALF_UP),
                reduit.divide(nbMessages, 2, RoundingMode.HALF_UP),
                offre.getDebut(),
                offre.getFin(),
                secondesRestantes);
    }
}