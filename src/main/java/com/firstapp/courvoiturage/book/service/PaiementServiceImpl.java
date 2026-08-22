package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.DTO.PaiementDto;
import com.firstapp.courvoiturage.book.DTO.PaiementRequestDto;
import com.firstapp.courvoiturage.book.entity.Paiement;
import com.firstapp.courvoiturage.book.entity.StatutPaiement;
import com.firstapp.courvoiturage.book.entity.Trajet;
import com.firstapp.courvoiturage.book.entity.Utilisateur;
import com.firstapp.courvoiturage.book.exeception.RessourceNotFoundException;
import com.firstapp.courvoiturage.book.repository.PaiementRepository;
import com.firstapp.courvoiturage.book.repository.TrajetRepository;
import com.firstapp.courvoiturage.book.repository.UtilisateurRepository;
import com.firstapp.courvoiturage.book.service.PaiementService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PaiementServiceImpl implements PaiementService {

    private final PaiementRepository paiementRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final TrajetRepository trajetRepository;

    @Override
    @Transactional
    public PaiementDto creerPaiement(PaiementRequestDto requestDto) {

        Utilisateur utilisateur = utilisateurRepository.findById(requestDto.getUtilisateurId())
                .orElseThrow(() -> new RessourceNotFoundException(
                        "utilisateur introuvable avec l'id : " + requestDto.getUtilisateurId()));

        Trajet trajet = null;
        if (requestDto.getTrajetId() != null) {
            trajet = trajetRepository.findById(requestDto.getTrajetId())
                    .orElseThrow(() -> new RessourceNotFoundException(
                            "trajet introuvable avec l'id : " + requestDto.getTrajetId()));
        }

        Paiement paiement = Paiement.builder()
                .utilisateur(utilisateur)
                .trajet(trajet)
                .montant(requestDto.getMontant())
                .methode(requestDto.getMethode())
                .build();

        // Simulation locale du traitement du paiement (pas de prestataire externe branche).
        // Pour brancher un vrai prestataire (Stripe/PayPal) plus tard, c'est ici qu'il
        // faudrait appeler leur API et mettre a jour le statut selon la reponse.
        paiement.setStatut(StatutPaiement.REUSSI);

        Paiement saved = paiementRepository.save(paiement);

        return toDto(saved);
    }

    @Override
    public PaiementDto getPaiementById(Long id) {
        Paiement paiement = paiementRepository.findById(id)
                .orElseThrow(() -> new RessourceNotFoundException("paiement introuvable avec l'id : " + id));
        return toDto(paiement);
    }

    @Override
    public List<PaiementDto> getPaiementsByUtilisateur(Long utilisateurId) {
        return paiementRepository.findByUtilisateurId(utilisateurId)
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public List<PaiementDto> getAllPaiements() {
        return paiementRepository.findAll()
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public PaiementDto rembourserPaiement(Long id) {
        Paiement paiement = paiementRepository.findById(id)
                .orElseThrow(() -> new RessourceNotFoundException("paiement introuvable avec l'id : " + id));

        paiement.setStatut(StatutPaiement.REMBOURSE);
        Paiement saved = paiementRepository.save(paiement);
        return toDto(saved);
    }

    private PaiementDto toDto(Paiement paiement) {
        return PaiementDto.builder()
                .id(paiement.getId())
                .utilisateurId(paiement.getUtilisateur().getId())
                .trajetId(paiement.getTrajet() != null ? paiement.getTrajet().getId() : null)
                .montant(paiement.getMontant())
                .statut(paiement.getStatut())
                .methode(paiement.getMethode())
                .referenceTransaction(paiement.getReferenceTransaction())
                .datePaiement(paiement.getDatePaiement())
                .build();
    }
}