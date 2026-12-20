package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.DTO.ReservationRequest;
import com.firstapp.courvoiturage.book.entity.Reservation;
import com.firstapp.courvoiturage.book.service.ReservationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reservations")
@CrossOrigin(origins = "http://localhost:4200") // Adaptez selon l'URL de votre Angular
public class ReservationController {

    @Autowired
    private com.firstapp.courvoiturage.book.service.UtilisateurCourantService utilisateurCourant;

    @Autowired
    private ReservationService reservationService;

    @PostMapping
    public ResponseEntity<?> createReservation(@RequestBody ReservationRequest request) {
        try {
            Reservation nouvelleReservation = reservationService.createReservation(
                    request.getPassagerId(),
                    request.getTrajetId(),
                    request.getNombrePlaces(),
                    request.getLatDepart(),
                    request.getLngDepart(),
                    request.getLatArrivee(),
                    request.getLngArrivee(),
                    request.getLieuDepartTexte(),
                    request.getLieuArriveeTexte()
            );
            return ResponseEntity.ok(nouvelleReservation);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }
    // 👇 AJOUTE CET ENDPOINT
    @GetMapping("/trajet/{trajetId}")
    public ResponseEntity<?> getByTrajet(@PathVariable Long trajetId) {
        try {
            return ResponseEntity.ok(reservationService.getReservationsByTrajet(trajetId));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<?> supprimerReservation(@PathVariable Long id) {
        try {
            reservationService.supprimerReservation(id);
            return ResponseEntity.ok().build();
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }
    @PutMapping("/{id}/confirmer")
    public ResponseEntity<?> confirmer(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(reservationService.confirmerReservation(id));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @PutMapping("/{id}/refuser")
    public ResponseEntity<?> refuser(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(reservationService.refuserReservation(id));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }



    // 👇 AJOUTE : le passager annule lui-même une réservation en attente qui lui appartient
    @DeleteMapping("/passager/{passagerId}/{reservationId}")
    public ResponseEntity<?> annulerReservationEnAttente(
            @PathVariable Long passagerId,
            @PathVariable Long reservationId) {
        try {
            reservationService.annulerReservationEnAttenteParPassager(passagerId, reservationId);
            return ResponseEntity.ok().build();
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }
    // 🔁 Réserver plusieurs dates d'un trajet régulier (ou toutes : abonnement)
    @lombok.Data
    public static class ReservationSerieRequete {
        private Long passagerId;
        private String serieId;
        private java.util.List<Long> trajetIds;
        private boolean toutesLesDates;
        private int nombrePlaces = 1;
    }

    @PostMapping("/serie")
    public ResponseEntity<?> reserverSerie(@RequestBody ReservationSerieRequete r) {
        try {
            if (!utilisateurCourant.get().getId().equals(r.getPassagerId())) {
                return ResponseEntity.status(403).body(new ErrorResponse("Action non autorisée."));
            }
            return ResponseEntity.ok(reservationService.reserverSerie(
                    r.getPassagerId(), r.getSerieId(), r.getTrajetIds(), r.isToutesLesDates(), r.getNombrePlaces()));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    // 🎫 Embarquement (conducteur)
    @GetMapping("/trajet/{trajetId}/embarquement")
    public ResponseEntity<?> listeEmbarquement(@PathVariable Long trajetId) {
        try {
            return ResponseEntity.ok(reservationService.listeEmbarquement(utilisateurCourant.get().getId(), trajetId));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @PostMapping("/trajet/{trajetId}/embarquement")
    public ResponseEntity<?> validerCode(@PathVariable Long trajetId, @RequestBody java.util.Map<String, String> body) {
        try {
            return ResponseEntity.ok(reservationService.validerCode(utilisateurCourant.get().getId(), trajetId, body.get("code")));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @PostMapping("/{reservationId}/presence")
    public ResponseEntity<?> presence(@PathVariable Long reservationId, @RequestParam boolean present) {
        try {
            reservationService.marquerPresence(utilisateurCourant.get().getId(), reservationId, present);
            return ResponseEntity.ok(java.util.Map.of("ok", true));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    // ↩️ Annulation par le passager (en attente ou confirmée, avant le départ)
    @PostMapping("/passager/{passagerId}/{reservationId}/annuler")
    public ResponseEntity<?> annulerParPassager(@PathVariable Long passagerId, @PathVariable Long reservationId) {
        try {
            if (!utilisateurCourant.get().getId().equals(passagerId)) {
                return ResponseEntity.status(403).body(new ErrorResponse("Action non autorisée."));
            }
            reservationService.annulerParPassager(passagerId, reservationId);
            return ResponseEntity.ok(java.util.Map.of("ok", true));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @GetMapping("/passager/{passagerId}")
    public ResponseEntity<?> getByPassager(@PathVariable Long passagerId) {
        try {
            return ResponseEntity.ok(reservationService.getReservationsByPassagerDto(passagerId));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }
}