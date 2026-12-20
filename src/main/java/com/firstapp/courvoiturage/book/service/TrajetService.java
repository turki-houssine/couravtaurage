package com.firstapp.courvoiturage.book.service;
import java.time.LocalTime;
import com.firstapp.courvoiturage.book.DTO.TrajetAvecPrixDto;
import com.firstapp.courvoiturage.book.DTO.TrajetCreateDto;
import com.firstapp.courvoiturage.book.DTO.TrajetDto;
import com.firstapp.courvoiturage.book.entity.*;
import com.firstapp.courvoiturage.book.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class TrajetService {

    private final UtilisateurRepository utilisateurRepository;
    private final TrajetRepository trajetRepository;
    private final VehiculeRepository vehiculeRepository;
    private final NotificationRepository notificationRepository;
    private final ReservationRepository reservationRepository;
    private final NotificationService notificationService;
    private final AvisRepository avisRepository;
    private final GroupeService groupeService;
    private final GroupeRepository groupeRepository;
    private final MessageGroupeRepository messageGroupeRepository;
    private final AiLocationService aiLocationService;
    private final GeocodingService geocodingService;
    private final AlerteTrajetService alerteTrajetService;
    private final DemandeTrajetService demandeTrajetService;
    private static final double EARTH_RADIUS_KM = 6371.0;

    private static final double FRACTION_MIN_FACTUREE = 0.10;

    private static final double EPSILON_ORDRE = 0.02;
    private static final double SEUIL_MAX_KM = 20.0;

    private static final java.util.Set<String> MOTS_DECLENCHANT_IA = java.util.Set.of(
            "près", "pres", "côté", "cote", "vers", "proche", "fac", "université", "universite",
            "quartier", "zone", "region", "région", "plage", "gare", "station", "hopital", "hôpital",
            "école", "ecole", "marché", "marche"
    );

    /** Nombre maximum de trajets créés d'un coup pour un trajet régulier. */
    private static final int MAX_TRAJETS_SERIE = 30;

    @Transactional
    public Trajet createTrajet(TrajetCreateDto dto) {
        // 👩 Seule une conductrice peut proposer un trajet « femmes uniquement »
        if (Boolean.TRUE.equals(dto.getFemmesUniquement())) {
            Utilisateur conductrice = dto.getConducteurId() == null ? null
                    : utilisateurRepository.findById(dto.getConducteurId()).orElse(null);
            if (conductrice == null || conductrice.getGenre() != com.firstapp.courvoiturage.book.entity.Genre.FEMME) {
                throw new RuntimeException("L'option « femmes uniquement » est réservée aux conductrices "
                        + "(indiquez « Femme » dans votre profil).");
            }
        }

        java.util.List<Integer> jours = dto.getRepetitionJours() == null ? java.util.List.of()
                : dto.getRepetitionJours().stream().filter(j -> j != null && j >= 1 && j <= 7).distinct().toList();
        int semaines = dto.getRepetitionSemaines() == null ? 0 : Math.max(0, Math.min(dto.getRepetitionSemaines(), 12));

        if (jours.isEmpty() || semaines == 0 || dto.getDateDepart() == null) {
            return apresPublication(creerUnTrajet(dto, null, java.time.Duration.ZERO));
        }

        // 🔁 Trajet régulier : on crée chaque occurrence (même heure) sur les jours choisis
        String serieId = java.util.UUID.randomUUID().toString();
        java.time.LocalDate premierJour = dto.getDateDepart().toLocalDate();
        java.time.LocalDate dernierJour = premierJour.plusWeeks(semaines).minusDays(1);
        Trajet premier = null;
        int crees = 0;
        for (java.time.LocalDate d = premierJour; !d.isAfter(dernierJour) && crees < MAX_TRAJETS_SERIE; d = d.plusDays(1)) {
            boolean estLePremier = d.equals(premierJour);
            if (!estLePremier && !jours.contains(d.getDayOfWeek().getValue())) continue;
            java.time.Duration decalage = java.time.Duration.ofDays(java.time.temporal.ChronoUnit.DAYS.between(premierJour, d));
            Trajet t = creerUnTrajet(dto, serieId, decalage);
            if (premier == null) premier = t;
            crees++;
        }
        return apresPublication(premier);
    }

    /**
     * 🔔 Après la publication (une seule fois, même pour un trajet régulier) :
     * alertes, demandes de passagers et anciens passagers de ce conducteur sont prévenus.
     */
    private Trajet apresPublication(Trajet t) {
        if (t == null) return null;
        alerteTrajetService.notifierCorrespondances(t);
        demandeTrajetService.notifierCorrespondances(t);
        notifierAnciensPassagers(t);
        return t;
    }

    /** 🔁 Les passagers qui ont déjà fait ce trajet avec ce conducteur sont prévenus. */
    private void notifierAnciensPassagers(Trajet t) {
        try {
            if (t.getConducteur() == null || t.getDateDepart() == null) return;
            java.util.Set<Long> dejaPrevenus = new java.util.HashSet<>();
            for (Utilisateur p : reservationRepository.anciensPassagersDuTrajet(
                    t.getConducteur().getId(), t.getVilleDepart(), t.getVilleArrivee())) {
                if (!dejaPrevenus.add(p.getId()) || dejaPrevenus.size() > 30) continue;
                notificationService.creerNotification(p, t, TypeNotification.ALERTE_TRAJET,
                        "🚗 " + t.getConducteur().getPrenom() + ", avec qui vous avez déjà voyagé, propose à nouveau "
                                + t.getVilleDepart() + " → " + t.getVilleArrivee() + " le "
                                + t.getDateDepart().format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM 'à' HH'h'mm", java.util.Locale.FRENCH))
                                + ".");
            }
        } catch (Exception e) {
            // une notification ne doit jamais empêcher la publication
        }
    }

    private Trajet creerUnTrajet(TrajetCreateDto dto, String serieId, java.time.Duration decalage) {
        Trajet trajet = new Trajet();
        trajet.setFemmesUniquement(Boolean.TRUE.equals(dto.getFemmesUniquement()));
        trajet.setSerieId(serieId);
        trajet.setLieuRendezVous(dto.getLieuRendezVous() == null || dto.getLieuRendezVous().isBlank()
                ? null : dto.getLieuRendezVous().trim());
        trajet.setLatRendezVous(dto.getLatRendezVous());
        trajet.setLngRendezVous(dto.getLngRendezVous());
        trajet.setPeageParPassager(dto.getPeageParPassager() != null && dto.getPeageParPassager().signum() > 0
                ? dto.getPeageParPassager() : null);
        trajet.setEtudiant(Boolean.TRUE.equals(dto.getEtudiant()));
        trajet.setBagage(java.util.List.of("PETIT", "MOYEN", "GRAND").contains(dto.getBagage()) ? dto.getBagage() : null);
        trajet.setClimatisation(dto.getClimatisation());
        trajet.setMusique(dto.getMusique());
        trajet.setAnimaux(dto.getAnimaux());
        trajet.setArrets(dto.getArrets() == null ? null : dto.getArrets().stream()
                .filter(a -> a != null && !a.isBlank()).map(a -> a.trim().replace("|", " "))
                .limit(8).reduce((a, b) -> a + "|" + b).orElse(null));
        trajet.setEvenementId(dto.getEvenementId());
        trajet.setVilleDepart(dto.getVilleDepart());
        trajet.setLatDepart(dto.getLatDepart());
        trajet.setLngDepart(dto.getLngDepart());
        trajet.setVilleArrivee(dto.getVilleArrivee());
        trajet.setLatArrivee(dto.getLatArrivee());
        trajet.setLngArrivee(dto.getLngArrivee());
        trajet.setDateDepart(dto.getDateDepart() != null ? dto.getDateDepart().plus(decalage) : null);
        trajet.setDateArrivee(dto.getDateArrivee() != null ? dto.getDateArrivee().plus(decalage) : null);
        trajet.setPrixParPlace(dto.getPrixParPlace());
        trajet.setPlacesDisponibles(dto.getPlacesDisponibles());
        trajet.setDescription(dto.getDescription());
        trajet.setStatut(dto.getStatut() != null ? dto.getStatut() : StatutTrajet.DISPONIBLE);

        if (dto.getConducteurId() != null) {
            Utilisateur conducteur = utilisateurRepository.findById(dto.getConducteurId())
                    .orElseThrow(() -> new RuntimeException("Conducteur introuvable avec l'ID : " + dto.getConducteurId()));
            trajet.setConducteur(conducteur);

            conducteur.setNombreTrajets(conducteur.getNombreTrajets() + 1);
            utilisateurRepository.save(conducteur);
        }

        if (dto.getVehiculeId() != null) {
            Vehicule vehicule = vehiculeRepository.findById(dto.getVehiculeId())
                    .orElseThrow(() -> new RuntimeException("Vehicule introuvable avec l'ID : " + dto.getVehiculeId()));
            trajet.setVehicule(vehicule);
        }

        Trajet saved = trajetRepository.save(trajet);
        actualiserStatutTrajet(saved);
        groupeService.creerGroupePourTrajet(saved);
        return saved;
    }

    public TrajetDto toDTO(Trajet t) {
        Utilisateur conducteur = t.getConducteur();

        return TrajetDto.builder()
                .id(t.getId())
                .villeDepart(t.getVilleDepart())
                .latDepart(t.getLatDepart())
                .lngDepart(t.getLngDepart())
                .villeArrivee(t.getVilleArrivee())
                .latArrivee(t.getLatArrivee())
                .lngArrivee(t.getLngArrivee())
                .dateDepart(t.getDateDepart())
                .dateArrivee(t.getDateArrivee())
                .vehiculeId(t.getVehicule() != null ? t.getVehicule().getId() : null)
                .prixParPlace(t.getPrixParPlace())
                .placesDisponibles(t.getPlacesDisponibles())
                .statut(t.getStatut())
                .conducteurId(conducteur != null ? conducteur.getId() : null)
                .conducteurNom(conducteur != null ? conducteur.getNom() : null)
                .conducteurPrenom(conducteur != null ? conducteur.getPrenom() : null)
                .conducteurPhotoUrl(conducteur != null ? conducteur.getPhotoUrl() : null)
                .noteMoyenneConducteur(conducteur != null && conducteur.getNoteMoyenneConducteur() != null
                        ? conducteur.getNoteMoyenneConducteur() : 0.0)
                .nombreAvisConducteur(conducteur != null && conducteur.getNombreAvisConducteur() != null
                        ? conducteur.getNombreAvisConducteur() : 0)
                .femmesUniquement(Boolean.TRUE.equals(t.getFemmesUniquement()))
                .serieId(t.getSerieId())
                .conducteurVerifie(conducteur != null && conducteur.isEstVerifie())
                .conducteurNombreTrajets(conducteur != null ? conducteur.getNombreTrajets() : 0)
                .badgesConducteur(badges(conducteur))
                .lieuRendezVous(t.getLieuRendezVous())
                .latRendezVous(t.getLatRendezVous())
                .lngRendezVous(t.getLngRendezVous())
                .peageParPassager(t.getPeageParPassager())
                .etudiant(Boolean.TRUE.equals(t.getEtudiant()))
                .conducteurNiveau(niveau(conducteur))
                .bagage(t.getBagage())
                .climatisation(t.getClimatisation())
                .musique(t.getMusique())
                .animaux(t.getAnimaux())
                .arrets(t.getArrets() == null || t.getArrets().isBlank() ? java.util.List.of()
                        : java.util.Arrays.asList(t.getArrets().split("\\|")))
                .evenementId(t.getEvenementId())
                .build();
    }

    /** 🏅 Niveau du conducteur selon ses trajets et ses avis. */
    public static String niveau(Utilisateur u) {
        if (u == null) return "DEBUTANT";
        int trajets = u.getNombreTrajets();
        int avis = u.getNombreAvisConducteur() != null ? u.getNombreAvisConducteur() : 0;
        double note = u.getNoteMoyenneConducteur() != null ? u.getNoteMoyenneConducteur() : 0;
        if (trajets >= 30 && avis >= 10 && note >= 4.6) return "AMBASSADEUR";
        if (trajets >= 10 && avis >= 3 && note >= 4.2) return "CONFIRME";
        if (trajets >= 3) return "REGULIER";
        return "DEBUTANT";
    }

    /** 🤝 Badges de confiance affichés à côté du conducteur. */
    public static List<String> badges(Utilisateur u) {
        List<String> b = new java.util.ArrayList<>();
        if (u == null) return b;
        if (u.isEstVerifie()) b.add("EMAIL_VERIFIE");
        if (u.getTelephone() != null && !u.getTelephone().isBlank()) {
            boolean confirme = u.getTelephoneVerifie() != null
                    && u.getTelephoneVerifie().equals(SmsService.normaliser(u.getTelephone()));
            b.add(confirme ? "TELEPHONE_VERIFIE" : "TELEPHONE");
        }
        if (u.getPhotoUrl() != null && !u.getPhotoUrl().isBlank()) b.add("PHOTO");
        int avis = u.getNombreAvisConducteur() != null ? u.getNombreAvisConducteur() : 0;
        double note = u.getNoteMoyenneConducteur() != null ? u.getNoteMoyenneConducteur() : 0;
        if (avis >= 3 && note >= 4.5) b.add("CONDUCTEUR_FIABLE");
        if (u.getNombreTrajets() >= 10) b.add("EXPERIMENTE");
        return b;
    }

    public Trajet getTrajetById(Long id) {
        Trajet trajet = trajetRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Trajet introuvable avec l'ID : " + id));
        actualiserStatutTrajet(trajet);
        return trajet;
    }

    /** Prochains trajets (30 max) dont la ville de départ / d'arrivée contient le texte donné. */
    public List<TrajetDto> prochainsParVille(String depart, String arrivee) {
        java.time.LocalDateTime maintenant = java.time.LocalDateTime.now(java.time.ZoneId.of("Africa/Tunis"));
        String d = normaliserVille(depart);
        String a = normaliserVille(arrivee);
        return trajetRepository.findAll().stream()
                .filter(t -> t.getDateDepart() != null && t.getDateDepart().isAfter(maintenant))
                .filter(t -> d.isEmpty() || villeCorrespond(t.getVilleDepart(), d))
                .filter(t -> a.isEmpty() || villeCorrespond(t.getVilleArrivee(), a))
                .sorted(java.util.Comparator.comparing(Trajet::getDateDepart))
                .limit(30)
                .map(this::toDTO)
                .toList();
    }

    /** « Nabeul, Nabeul, Tunisie » ne doit pas correspondre à « Tunis » : on ignore le pays et on compare des mots entiers. */
    private static boolean villeCorrespond(String villeTrajet, String recherche) {
        String v = normaliserVille(villeTrajet).replaceAll("\\btunisie\\b", " ");
        return java.util.regex.Pattern.compile("\\b" + java.util.regex.Pattern.quote(recherche) + "\\b").matcher(v).find();
    }

    private static String normaliserVille(String v) {
        if (v == null) return "";
        String s = java.text.Normalizer.normalize(v, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return s.toLowerCase().replace('-', ' ').trim();
    }

    public List<TrajetDto> getAllTrajetsDto(Long excludeConducteurId) {
        actualiserTousLesStatuts();

        List<Trajet> trajets;

        if (excludeConducteurId != null) {
            trajets = trajetRepository.findByConducteurIdNot(excludeConducteurId);
        } else {
            trajets = trajetRepository.findAll();
        }

        return trajets.stream()
                .map(this::toDTO)
                .toList();
    }
    // 👇 AJOUTÉ : filtres de la carte interactive
    public List<TrajetDto> filtrerTrajets(
            LocalDateTime dateMin,
            LocalDateTime dateMax,
            LocalTime heureMin,
            LocalTime heureMax,
            Double noteMin,
            BigDecimal prixMax,
            Integer placesMin,
            Long excludeConducteurId) {

        actualiserTousLesStatuts();

        return trajetRepository.findAll().stream()
                // trajets non terminés et non annulés
                .filter(t -> t.getStatut() != StatutTrajet.TERMINE
                        && t.getStatut() != StatutTrajet.ANNULE)

                // exclure les trajets de l'utilisateur connecté
                .filter(t -> excludeConducteurId == null
                        || t.getConducteur() == null
                        || !excludeConducteurId.equals(t.getConducteur().getId()))

                // intervalle de dates (date de départ)
                .filter(t -> dateMin == null
                        || (t.getDateDepart() != null && !t.getDateDepart().isBefore(dateMin)))
                .filter(t -> dateMax == null
                        || (t.getDateDepart() != null && !t.getDateDepart().isAfter(dateMax)))

                // intervalle d'heures dans la journée (ex: 08:00 -> 12:00)
                .filter(t -> heureDansIntervalle(t.getDateDepart(), heureMin, heureMax))

                // note minimale du conducteur (étoiles)
                .filter(t -> {
                    if (noteMin == null) return true;
                    Utilisateur c = t.getConducteur();
                    double note = (c != null && c.getNoteMoyenneConducteur() != null)
                            ? c.getNoteMoyenneConducteur() : 0.0;
                    return note >= noteMin;
                })

                // prix maximum par place
                .filter(t -> prixMax == null
                        || (t.getPrixParPlace() != null && t.getPrixParPlace().compareTo(prixMax) <= 0))

                // nombre de places minimum
                .filter(t -> placesMin == null || t.getPlacesDisponibles() >= placesMin)

                .sorted((a, b) -> {
                    if (a.getDateDepart() == null) return 1;
                    if (b.getDateDepart() == null) return -1;
                    return a.getDateDepart().compareTo(b.getDateDepart());
                })
                .map(this::toDTO)
                .toList();
    }

    // 👇 AJOUTÉ : gère aussi les intervalles qui passent minuit (ex: 22:00 -> 02:00)
    private boolean heureDansIntervalle(LocalDateTime dateDepart, LocalTime min, LocalTime max) {
        if (min == null && max == null) return true;
        if (dateDepart == null) return false;

        LocalTime h = dateDepart.toLocalTime();

        if (min != null && max != null) {
            if (min.isAfter(max)) {
                return !h.isBefore(min) || !h.isAfter(max); // passe minuit
            }
            return !h.isBefore(min) && !h.isAfter(max);
        }
        if (min != null) return !h.isBefore(min);
        return !h.isAfter(max);
    }

    @Transactional
    public Trajet diminuerPlaces(Long id, int nombrePlacesReservees) {
        Trajet trajet = getTrajetById(id);

        if (trajet.getPlacesDisponibles() < nombrePlacesReservees) {
            throw new RuntimeException("Pas assez de places disponibles pour ce trajet !");
        }

        trajet.setPlacesDisponibles(trajet.getPlacesDisponibles() - nombrePlacesReservees);
        actualiserStatutTrajet(trajet);

        return trajetRepository.save(trajet);
    }

    public List<Trajet> getTrajetsByConducteurId(Long conducteurId) {
        List<Trajet> trajets = trajetRepository.findByConducteurId(conducteurId);
        trajets.forEach(this::actualiserStatutTrajet);
        return trajets;
    }

    @Transactional
    public Trajet modifierTrajet(Long id, TrajetCreateDto dto) {
        Trajet trajet = trajetRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Trajet introuvable."));

        if (dto.getVilleDepart() != null) {
            trajet.setVilleDepart(dto.getVilleDepart());
        }
        if (dto.getLatDepart() != null) {
            trajet.setLatDepart(dto.getLatDepart());
        }
        if (dto.getLngDepart() != null) {
            trajet.setLngDepart(dto.getLngDepart());
        }
        if (dto.getVilleArrivee() != null) {
            trajet.setVilleArrivee(dto.getVilleArrivee());
        }
        if (dto.getLatArrivee() != null) {
            trajet.setLatArrivee(dto.getLatArrivee());
        }
        if (dto.getLngArrivee() != null) {
            trajet.setLngArrivee(dto.getLngArrivee());
        }
        if (dto.getDateDepart() != null) {
            trajet.setDateDepart(dto.getDateDepart());
        }
        if (dto.getDateArrivee() != null) {
            trajet.setDateArrivee(dto.getDateArrivee());
        }
        if (dto.getPrixParPlace() != null) {
            trajet.setPrixParPlace(dto.getPrixParPlace());
        }
        if (dto.getDescription() != null) {
            trajet.setDescription(dto.getDescription());
        }
        if (dto.getStatut() != null) {
            trajet.setStatut(dto.getStatut());
        }

        trajet.setPlacesDisponibles(dto.getPlacesDisponibles());

        if (dto.getStatut() == null) {
            actualiserStatutTrajet(trajet);
        }

        return trajetRepository.save(trajet);
    }

    @Transactional
    public void supprimerTrajet(Long id) {
        if (!trajetRepository.existsById(id)) {
            throw new RuntimeException("Trajet non trouvé avec l'id : " + id);
        }

        Groupe groupe = groupeRepository.findByTrajetId(id).orElse(null);
        if (groupe != null) {
            messageGroupeRepository.deleteByGroupeId(groupe.getId());
        }

        reservationRepository.deleteByTrajetId(id);
        notificationRepository.deleteByTrajetId(id);
        avisRepository.deleteByTrajetId(id);
        groupeRepository.deleteByTrajetId(id);
        trajetRepository.deleteById(id);
    }

    @Transactional
    public void actualiserStatutTrajet(Trajet trajet) {
        if (trajet.getStatut() == StatutTrajet.ANNULE) {
            return;
        }

        StatutTrajet nouveauStatut;

        if (trajet.getDateArrivee() != null && trajet.getDateArrivee().isBefore(LocalDateTime.now())) {
            nouveauStatut = StatutTrajet.TERMINE;
        } else if (trajet.getPlacesDisponibles() <= 0) {
            nouveauStatut = StatutTrajet.COMPLET;
        } else {
            nouveauStatut = StatutTrajet.DISPONIBLE;
        }

        if (trajet.getStatut() != nouveauStatut) {
            trajet.setStatut(nouveauStatut);
            trajetRepository.save(trajet);
        }
    }

    @Transactional
    public void actualiserTousLesStatuts() {
        List<Trajet> trajets = trajetRepository.findAll();
        for (Trajet trajet : trajets) {
            actualiserStatutTrajet(trajet);
        }
    }

    @Transactional
    public Trajet annulerTrajet(Long id) {
        Trajet trajet = trajetRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Trajet introuvable avec l'ID : " + id));

        trajet.setStatut(StatutTrajet.ANNULE);
        return trajetRepository.save(trajet);
    }

    /** 🔁 Prochaines dates d'un trajet régulier (heure tunisienne). */
    public List<TrajetDto> getSerie(String serieId) {
        return trajetRepository.findBySerieIdAndDateDepartAfterOrderByDateDepartAsc(
                        serieId, java.time.LocalDateTime.now(java.time.ZoneId.of("Africa/Tunis")))
                .stream().map(this::toDTO).toList();
    }

    public TrajetDto getTrajetByIdDto(Long id) {
        Trajet trajet = getTrajetById(id);
        return toDTO(trajet);
    }

    public Map<String, Object> rechercherParLangageNaturelAvecDestination(
            String texteDepart, String texteArrivee, double maxDeviationKm) {

        double[] coordsDepart = resoudreLieuAvecFallback(texteDepart);
        double[] coordsArrivee = resoudreLieuAvecFallback(texteArrivee);

        List<TrajetAvecPrixDto> trajets = trouverTrajetsSurLeChemin(
                coordsDepart[0], coordsDepart[1],
                coordsArrivee[0], coordsArrivee[1],
                maxDeviationKm
        );

        return Map.of(
                "texteDepartOriginal", texteDepart,
                "texteArriveeOriginal", texteArrivee,
                "latDepart", coordsDepart[0],
                "lngDepart", coordsDepart[1],
                "latArrivee", coordsArrivee[0],
                "lngArrivee", coordsArrivee[1],
                "trajets", trajets
        );
    }

    // 👇 AJOUT — recherche SANS IA : géocodage direct uniquement, jamais d'appel à Gemini
    public Map<String, Object> rechercherSansIA(String texteDepart, String texteArrivee, double maxDeviationKm) {
        double[] coordsDepart = resoudreLieuSansIA(texteDepart);
        double[] coordsArrivee = resoudreLieuSansIA(texteArrivee);

        List<TrajetAvecPrixDto> trajets = trouverTrajetsSurLeChemin(
                coordsDepart[0], coordsDepart[1],
                coordsArrivee[0], coordsArrivee[1],
                maxDeviationKm
        );

        return Map.of(
                "texteDepartOriginal", texteDepart,
                "texteArriveeOriginal", texteArrivee,
                "latDepart", coordsDepart[0],
                "lngDepart", coordsDepart[1],
                "latArrivee", coordsArrivee[0],
                "lngArrivee", coordsArrivee[1],
                "trajets", trajets
        );
    }

    // 👇 AJOUT — recherche AVEC IA : force la normalisation par Gemini avant géocodage
    public Map<String, Object> rechercherAvecIA(String texteDepart, String texteArrivee, double maxDeviationKm) {
        long debut = System.currentTimeMillis();

        // 👇 UN SEUL appel Gemini pour le départ ET l'arrivée (avant : 2 appels successifs -> 2x plus lent)
        String[] lieux = aiLocationService.interpreterLieuxDepartArrivee(texteDepart, texteArrivee);
        double[] coordsDepart = geocoderLieuNormalise(lieux[0], texteDepart);
        double[] coordsArrivee = geocoderLieuNormalise(lieux[1], texteArrivee);

        List<TrajetAvecPrixDto> trajets = trouverTrajetsSurLeChemin(
                coordsDepart[0], coordsDepart[1],
                coordsArrivee[0], coordsArrivee[1],
                maxDeviationKm
        );

        System.out.println("⏱️ Recherche IA " + texteDepart + " -> " + texteArrivee + " : " + (System.currentTimeMillis() - debut) + " ms");

        return Map.of(
                "texteDepartOriginal", texteDepart,
                "texteArriveeOriginal", texteArrivee,
                "latDepart", coordsDepart[0],
                "lngDepart", coordsDepart[1],
                "latArrivee", coordsArrivee[0],
                "lngArrivee", coordsArrivee[1],
                "trajets", trajets
        );
    }

    private double[] toXY(double lat, double lng, double latRef) {
        double x = Math.toRadians(lng) * Math.cos(Math.toRadians(latRef)) * EARTH_RADIUS_KM;
        double y = Math.toRadians(lat) * EARTH_RADIUS_KM;
        return new double[]{x, y};
    }

    private double[] projeterPointSurTrajet(Trajet t, double latP, double lngP) {
        double latRef = (t.getLatDepart() + t.getLatArrivee()) / 2.0;
        double[] A = toXY(t.getLatDepart(), t.getLngDepart(), latRef);
        double[] B = toXY(t.getLatArrivee(), t.getLngArrivee(), latRef);
        double[] P = toXY(latP, lngP, latRef);

        double ABx = B[0] - A[0], ABy = B[1] - A[1];
        double APx = P[0] - A[0], APy = P[1] - A[1];

        double abLenSq = ABx * ABx + ABy * ABy;
        double tParam = (abLenSq == 0) ? 0 : (APx * ABx + APy * ABy) / abLenSq;

        double tClamped = Math.max(-0.1, Math.min(1.1, tParam));

        double projX = A[0] + tClamped * ABx;
        double projY = A[1] + tClamped * ABy;
        double dx = P[0] - projX, dy = P[1] - projY;

        double distance = Math.sqrt(dx * dx + dy * dy);
        return new double[]{tParam, distance};
    }

    private double distancePointVersTrajet(Trajet t, double latP, double lngP) {
        return projeterPointSurTrajet(t, latP, lngP)[1];
    }

    private double distanceHaversineKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_KM * c;
    }

    private boolean directionCoherente(Trajet t, double latDepart, double lngDepart,
                                       double latArrivee, double lngArrivee) {
        double latRef = (t.getLatDepart() + t.getLatArrivee()) / 2.0;

        double[] trajetOrigine = toXY(t.getLatDepart(), t.getLngDepart(), latRef);
        double[] trajetDest = toXY(t.getLatArrivee(), t.getLngArrivee(), latRef);
        double tvx = trajetDest[0] - trajetOrigine[0];
        double tvy = trajetDest[1] - trajetOrigine[1];

        double[] rechercheDep = toXY(latDepart, lngDepart, latRef);
        double[] rechercheArr = toXY(latArrivee, lngArrivee, latRef);
        double rvx = rechercheArr[0] - rechercheDep[0];
        double rvy = rechercheArr[1] - rechercheDep[1];

        double normTrajet = Math.sqrt(tvx * tvx + tvy * tvy);
        double normRecherche = Math.sqrt(rvx * rvx + rvy * rvy);
        if (normTrajet == 0 || normRecherche == 0) return false;

        double cosAngle = (tvx * rvx + tvy * rvy) / (normTrajet * normRecherche);
        return cosAngle > 0.5;
    }

    public List<TrajetDto> trouverTrajetsSurLeChemin(double latPoint, double lngPoint, double maxDeviationKm) {
        actualiserTousLesStatuts();

        List<Trajet> disponibles = trajetRepository.findByStatut(StatutTrajet.DISPONIBLE);

        return disponibles.stream()
                .filter(t -> t.getLatDepart() != null && t.getLngDepart() != null
                        && t.getLatArrivee() != null && t.getLngArrivee() != null)
                .map(t -> new Object[]{t, distancePointVersTrajet(t, latPoint, lngPoint)})
                .filter(arr -> (double) arr[1] <= maxDeviationKm)
                .sorted((a, b) -> Double.compare((double) a[1], (double) b[1]))
                .map(arr -> toDTO((Trajet) arr[0]))
                .toList();
    }

    public List<TrajetAvecPrixDto> trouverTrajetsSurLeChemin(
            double latDepart, double lngDepart,
            double latArrivee, double lngArrivee,
            double maxDeviationKm) {

        actualiserTousLesStatuts();

        List<Trajet> disponibles = trajetRepository.findByStatut(StatutTrajet.DISPONIBLE);

        return disponibles.stream()
                .filter(t -> t.getLatDepart() != null && t.getLngDepart() != null
                        && t.getLatArrivee() != null && t.getLngArrivee() != null)
                .filter(t -> directionCoherente(t, latDepart, lngDepart, latArrivee, lngArrivee))
                .map(t -> {
                    double[] projDepart = projeterPointSurTrajet(t, latDepart, lngDepart);
                    double[] projArrivee = projeterPointSurTrajet(t, latArrivee, lngArrivee);

                    double distanceTrajetKm = distanceHaversineKm(
                            t.getLatDepart(), t.getLngDepart(),
                            t.getLatArrivee(), t.getLngArrivee());

                    double seuilAdapte = Math.min(
                            SEUIL_MAX_KM,
                            Math.max(maxDeviationKm, distanceTrajetKm * 0.15)
                    );

                    return new Object[]{t, projDepart, projArrivee, seuilAdapte};
                })
                .filter(arr -> {
                    double[] pd = (double[]) arr[1];
                    double[] pa = (double[]) arr[2];
                    double seuil = (double) arr[3];
                    return pd[1] <= seuil && pa[1] <= seuil && pd[0] < pa[0] + EPSILON_ORDRE;
                })
                .sorted((a, b) -> {
                    double distA = ((double[]) a[1])[1] + ((double[]) a[2])[1];
                    double distB = ((double[]) b[1])[1] + ((double[]) b[2])[1];
                    return Double.compare(distA, distB);
                })
                .map(arr -> {
                    Trajet t = (Trajet) arr[0];
                    double tDepart = Math.max(0, Math.min(1, ((double[]) arr[1])[0]));
                    double tArrivee = Math.max(0, Math.min(1, ((double[]) arr[2])[0]));

                    double distanceTotaleKm = distanceHaversineKm(
                            t.getLatDepart(), t.getLngDepart(),
                            t.getLatArrivee(), t.getLngArrivee());

                    double fraction = Math.max(FRACTION_MIN_FACTUREE,
                            Math.min(1.0, tArrivee - tDepart));

                    double distanceSegmentKm = fraction * distanceTotaleKm;

                    BigDecimal prixEstime = t.getPrixParPlace()
                            .multiply(BigDecimal.valueOf(fraction))
                            .setScale(2, RoundingMode.HALF_UP);

                    return new TrajetAvecPrixDto(
                            toDTO(t),
                            Math.round(distanceSegmentKm * 100.0) / 100.0,
                            Math.round(distanceTotaleKm * 100.0) / 100.0,
                            prixEstime
                    );
                })
                .toList();
    }

    public BigDecimal calculerPrixSegment(Long trajetId,
                                          double latDepartPassager, double lngDepartPassager,
                                          double latArriveePassager, double lngArriveePassager) {
        Trajet t = getTrajetById(trajetId);

        double[] projDepart = projeterPointSurTrajet(t, latDepartPassager, lngDepartPassager);
        double[] projArrivee = projeterPointSurTrajet(t, latArriveePassager, lngArriveePassager);

        double tDepart = Math.max(0, Math.min(1, projDepart[0]));
        double tArrivee = Math.max(0, Math.min(1, projArrivee[0]));

        double fraction = Math.max(FRACTION_MIN_FACTUREE, Math.min(1.0, tArrivee - tDepart));

        return t.getPrixParPlace()
                .multiply(BigDecimal.valueOf(fraction))
                .setScale(2, RoundingMode.HALF_UP);
    }

    private boolean necessiteIA(String texte) {
        if (texte == null) return false;
        String texteLower = texte.toLowerCase().trim();

        if (texteLower.split("\\s+").length > 3) {
            return true;
        }

        for (String mot : MOTS_DECLENCHANT_IA) {
            if (texteLower.contains(mot)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Résout un lieu en coordonnées, en n'utilisant l'IA qu'en dernier recours,
     * et en retentant avec juste le nom de la ville si le lieu précis normalisé
     * par l'IA n'est pas trouvé par Nominatim (ex: "ISET Charguia, Tunis, Tunisie"
     * introuvable -> on retente avec "Tunis, Tunisie" seulement).
     */
    private double[] resoudreLieuAvecFallback(String texte) {
        if (!necessiteIA(texte)) {
            try {
                return geocodingService.geocoder(texte + ", Tunisie");
            } catch (RuntimeException e) {
                // Échec du géocodage direct -> on retente avec l'IA en dernier recours
            }
        }

        return resoudreLieuAvecIA(texte);
    }

    // 👇 AJOUT — résolution SANS IA : géocodage direct uniquement, jamais d'IA
    private double[] resoudreLieuSansIA(String texte) {
        return geocodingService.geocoder(texte + ", Tunisie");
    }

    // 👇 AJOUT — résolution AVEC IA : force la normalisation par Gemini avant géocodage
    private double[] resoudreLieuAvecIA(String texte) {
        String lieuNormalise = aiLocationService.interpreterLieu(texte);
        return geocoderLieuNormalise(lieuNormalise, texte);
    }

    // 👇 Géocode un lieu déjà normalisé par Gemini (avec repli sur la ville seule si besoin)
    private double[] geocoderLieuNormalise(String lieuNormalise, String texte) {
        if (lieuNormalise == null || lieuNormalise.isBlank() || "INCONNU".equalsIgnoreCase(lieuNormalise.trim())) {
            throw new RuntimeException("Je n'ai pas compris le lieu \"" + texte + "\", peux-tu préciser (ville, quartier) ?");
        }

        try {
            return geocodingService.geocoder(lieuNormalise);
        } catch (RuntimeException e) {
            String villeSeule = extraireVilleDeSecours(lieuNormalise);
            if (villeSeule != null && !villeSeule.isBlank()) {
                try {
                    return geocodingService.geocoder(villeSeule + ", Tunisie");
                } catch (RuntimeException e2) {
                    // tombe dans le throw ci-dessous
                }
            }
            throw new RuntimeException("Je n'ai pas pu localiser \"" + lieuNormalise + "\" précisément. Essaie avec juste le nom de la ville.");
        }
    }

    /**
     * Extrait une ville "de secours" à partir d'un lieu normalisé précis
     * (ex: "ISET Charguia, Tunis, Tunisie" -> "Tunis"), pour retenter un
     * géocodage plus permissif si le lieu exact n'est pas trouvé.
     */
    private String extraireVilleDeSecours(String lieuNormalise) {
        String[] parties = lieuNormalise.split(",");
        if (parties.length >= 2) {
            return parties[parties.length - 2].trim();
        }
        return null;
    }
}