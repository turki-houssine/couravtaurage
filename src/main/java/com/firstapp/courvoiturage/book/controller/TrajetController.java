package com.firstapp.courvoiturage.book.controller;
import org.springframework.format.annotation.DateTimeFormat;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;

import com.firstapp.courvoiturage.book.DTO.TrajetCreateDto;
import com.firstapp.courvoiturage.book.DTO.TrajetDto;
import com.firstapp.courvoiturage.book.entity.Trajet;
import com.firstapp.courvoiturage.book.service.TrajetService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@CrossOrigin(origins = "http://localhost:4200")
@RestController
@RequestMapping("/trajets") // 👈 Modifié ici pour correspondre à Angular
@RequiredArgsConstructor
public class TrajetController {

    private final TrajetService trajetService;

    // 🎯 GET http://localhost:8082/trajets/{id}

    @GetMapping("/{id}")
    public TrajetDto getById(@PathVariable Long id) {
        return trajetService.getTrajetByIdDto(id);
    }


    // 🎯 GET http://localhost:8082/trajets
    // 🔁 Les prochaines dates d'un trajet régulier
    /** 🔎 Pages « covoiturage Tunis → Sousse » : prochains trajets entre deux villes (public). */
    @GetMapping("/ville")
    public List<TrajetDto> parVille(@RequestParam(required = false) String depart,
                                    @RequestParam(required = false) String arrivee) {
        return trajetService.prochainsParVille(depart, arrivee);
    }

    @GetMapping("/serie/{serieId}")
    public List<TrajetDto> getSerie(@PathVariable String serieId) {
        return trajetService.getSerie(serieId);
    }

    @GetMapping
    public List<TrajetDto> getAll(@RequestParam(required = false) Long excludeConducteurId) {
        return trajetService.getAllTrajetsDto(excludeConducteurId);
    }
    // 🎯 POST http://localhost:8082/trajets
    // ✅ Correct
    @PostMapping
    public Trajet create(@RequestBody TrajetCreateDto dto) {
        return trajetService.createTrajet(dto);
    }
    @GetMapping("/conducteur/{id}")
    public ResponseEntity<List<Trajet>> getTrajetsByConducteur(@PathVariable Long id) {
        List<Trajet> trajets = trajetService.getTrajetsByConducteurId(id);


        if (trajets.isEmpty()) {
            return ResponseEntity.noContent().build();
        }

        return ResponseEntity.ok(trajets);
    }
    @PutMapping("/{id}")
    public ResponseEntity<?> modifier(@PathVariable Long id, @RequestBody TrajetCreateDto dto) {
        try {
            Trajet trajetModifie = trajetService.modifierTrajet(id, dto);
            return ResponseEntity.ok(trajetModifie);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<?> supprimer(@PathVariable Long id) {
        try {
            trajetService.supprimerTrajet(id);
            return ResponseEntity.ok().build();
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    // 🎯 POST http://localhost:8082/trajets/recherche-langage-naturel-trajet
    // Recherche hybride : IA uniquement si le texte est jugé "vague" (comportement historique)
    @PostMapping("/recherche-langage-naturel-trajet")
    public ResponseEntity<?> rechercheLangageNaturelAvecDestination(@RequestBody Map<String, String> body) {
        try {
            String texteDepart = body.get("texteDepart");
            String texteArrivee = body.get("texteArrivee");
            double maxDeviationKm = body.containsKey("maxDeviationKm")
                    ? Double.parseDouble(body.get("maxDeviationKm")) : 5.0;

            Map<String, Object> resultat = trajetService.rechercherParLangageNaturelAvecDestination(
                    texteDepart, texteArrivee, maxDeviationKm);
            return ResponseEntity.ok(resultat);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    // 👇 AJOUT — 🎯 POST http://localhost:8082/trajets/recherche-sans-ia
    // Recherche SANS IA : géocodage direct uniquement (Nominatim), jamais d'appel à Gemini
    @PostMapping("/recherche-sans-ia")
    public ResponseEntity<?> rechercheSansIA(@RequestBody Map<String, String> body) {
        try {
            String texteDepart = body.get("texteDepart");
            String texteArrivee = body.get("texteArrivee");
            double maxDeviationKm = body.containsKey("maxDeviationKm")
                    ? Double.parseDouble(body.get("maxDeviationKm")) : 5.0;

            Map<String, Object> resultat = trajetService.rechercherSansIA(
                    texteDepart, texteArrivee, maxDeviationKm);
            return ResponseEntity.ok(resultat);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    // 👇 AJOUT — 🎯 POST http://localhost:8082/trajets/recherche-avec-ia
    // Recherche AVEC IA : force la normalisation du lieu par Gemini avant géocodage
    @PostMapping("/recherche-avec-ia")
    public ResponseEntity<?> rechercheAvecIA(@RequestBody Map<String, String> body) {
        try {
            String texteDepart = body.get("texteDepart");
            String texteArrivee = body.get("texteArrivee");
            double maxDeviationKm = body.containsKey("maxDeviationKm")
                    ? Double.parseDouble(body.get("maxDeviationKm")) : 5.0;

            Map<String, Object> resultat = trajetService.rechercherAvecIA(
                    texteDepart, texteArrivee, maxDeviationKm);
            return ResponseEntity.ok(resultat);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }
    @GetMapping("/filtrer")
    public List<TrajetDto> filtrer(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dateMin,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dateMax,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime heureMin,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime heureMax,

            @RequestParam(required = false) Double noteMin,
            @RequestParam(required = false) BigDecimal prixMax,
            @RequestParam(required = false) Integer placesMin,
            @RequestParam(required = false) Long excludeConducteurId) {

        return trajetService.filtrerTrajets(
                dateMin, dateMax, heureMin, heureMax,
                noteMin, prixMax, placesMin, excludeConducteurId);
    }
}