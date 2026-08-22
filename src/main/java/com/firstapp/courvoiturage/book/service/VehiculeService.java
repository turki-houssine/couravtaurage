package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.DTO.VehiculeDto;
import com.firstapp.courvoiturage.book.entity.StatutTrajet;
import com.firstapp.courvoiturage.book.entity.Trajet;
import com.firstapp.courvoiturage.book.entity.Utilisateur;
import com.firstapp.courvoiturage.book.entity.Vehicule;
import com.firstapp.courvoiturage.book.mapper.VehiculeMapper;
import com.firstapp.courvoiturage.book.repository.TrajetRepository;
import com.firstapp.courvoiturage.book.repository.UtilisateurRepository;
import com.firstapp.courvoiturage.book.repository.VehiculeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class VehiculeService {

    private final VehiculeMapper vehiculeMapper;
    private final VehiculeRepository vehiculeRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final TrajetRepository trajetRepository;

    // Statuts de trajet considérés comme "actifs" : on refuse de supprimer un
    // véhicule tant qu'il est rattaché à un trajet dans un de ces états, pour
    // ne pas casser silencieusement un trajet encore en cours / à venir.
    private static final Set<StatutTrajet> STATUTS_ACTIFS = Set.of(
            StatutTrajet.DISPONIBLE,
            StatutTrajet.COMPLET
    );

    public VehiculeDto getvehiculebyid(Long id) throws Exception {
        Vehicule v = vehiculeRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("votre vehicule n est pas desponible ici!!"));
        return vehiculeMapper.toDto(v);
    }

    // 👇 NOUVELLE MÉTHODE — tous les véhicules d'un utilisateur
    public List<VehiculeDto> getVehiculesByUtilisateurId(Long utilisateurId) {
        List<Vehicule> vehicules = vehiculeRepository.findByProprietaireId(utilisateurId);
        return vehicules.stream()
                .map(VehiculeMapper::toDto)
                .collect(Collectors.toList());
    }

    public VehiculeDto creerVehicule(VehiculeDto dto) {
        Utilisateur proprietaire = utilisateurRepository.findById(dto.getProprietaireId())
                .orElseThrow(() -> new RuntimeException("Propriétaire introuvable."));

        Vehicule vehicule = new Vehicule();
        vehicule.setMarque(dto.getMarque());
        vehicule.setModele(dto.getModele());
        vehicule.setCouleur(dto.getCouleur());
        vehicule.setImmatriculation(dto.getImmatriculation());
        vehicule.setNombrePlaces(dto.getNombrePlaces());
        vehicule.setPhotoUrl(dto.getPhotoUrl()); // reste null si non fourni
        vehicule.setProprietaire(proprietaire);

        Vehicule saved = vehiculeRepository.save(vehicule);
        return VehiculeMapper.toDto(saved);
    }

    public VehiculeDto modifierVehicule(Long id, VehiculeDto dto) {
        Vehicule vehicule = vehiculeRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Véhicule introuvable."));

        vehicule.setMarque(dto.getMarque());
        vehicule.setModele(dto.getModele());
        vehicule.setCouleur(dto.getCouleur());
        vehicule.setImmatriculation(dto.getImmatriculation());
        vehicule.setNombrePlaces(dto.getNombrePlaces());
        if (dto.getPhotoUrl() != null) {
            vehicule.setPhotoUrl(dto.getPhotoUrl()); // ne l'écrase pas si absent
        }

        Vehicule updated = vehiculeRepository.save(vehicule);
        return VehiculeMapper.toDto(updated);
    }

    /**
     * Supprime un véhicule.
     *
     * PROBLÈME RÉSOLU ICI : un véhicule peut être référencé par des trajets
     * (trajet.vehicule_id), donc un DELETE brut échoue avec une violation de
     * contrainte FK (FK4r5xgwaqlaxv5qrw7fjk8p1xy) dès qu'au moins un trajet le
     * référence encore.
     *
     * Stratégie :
     * 1. On récupère tous les trajets qui référencent ce véhicule.
     * 2. Si l'un d'eux est encore ACTIF (DISPONIBLE ou COMPLET), on refuse la
     *    suppression avec un message clair : l'utilisateur doit d'abord
     *    annuler ce trajet ou lui assigner un autre véhicule.
     * 3. Sinon (trajets seulement TERMINE / ANNULE, ou aucun trajet), on
     *    détache le véhicule de ces trajets (vehicule_id = NULL) avant de le
     *    supprimer, pour ne pas perdre l'historique des trajets passés.
     */
    @Transactional
    public void supprimerVehicule(Long id) {
        if (!vehiculeRepository.existsById(id)) {
            throw new RuntimeException("Véhicule introuvable, suppression impossible.");
        }

        List<Trajet> trajetsLies = trajetRepository.findByVehiculeId(id);

        boolean utiliseParTrajetActif = trajetsLies.stream()
                .anyMatch(t -> STATUTS_ACTIFS.contains(t.getStatut()));

        if (utiliseParTrajetActif) {
            throw new RuntimeException(
                    "Impossible de supprimer ce véhicule : il est encore utilisé sur un ou "
                            + "plusieurs trajets en cours ou à venir. Annule ou termine d'abord "
                            + "ce(s) trajet(s), ou assigne-leur un autre véhicule, avant de "
                            + "supprimer celui-ci."
            );
        }

        // À ce stade, les trajets liés (s'il y en a) sont TERMINE ou ANNULE :
        // on les détache pour préserver leur historique sans bloquer la
        // suppression du véhicule.
        for (Trajet t : trajetsLies) {
            t.setVehicule(null);
            trajetRepository.save(t);
        }

        vehiculeRepository.deleteById(id);
    }

    public void modifierPhotoUniquement(Long id, String nouvellePhotoUrl) {
        Vehicule vehicule = vehiculeRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Véhicule introuvable."));
        vehicule.setPhotoUrl(nouvellePhotoUrl);
        vehiculeRepository.save(vehicule);
    }
}