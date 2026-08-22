package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.DTO.NotificationCreateDto;
import com.firstapp.courvoiturage.book.DTO.NotificationDto;
import com.firstapp.courvoiturage.book.entity.Notification;
import com.firstapp.courvoiturage.book.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@CrossOrigin(origins = "http://localhost:4200")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;



    @PutMapping("/{id}/marquer-lue")
    public ResponseEntity<?> marquerLue(@PathVariable Long id) {
        try {
            notificationService.marquerCommeLue(id);
            return ResponseEntity.ok().build();
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @PostMapping
    public ResponseEntity<?> creerNotification(@Valid @RequestBody NotificationCreateDto dto) {
        try {
            Notification notif = notificationService.creerNotificationDto(dto);
            return ResponseEntity.ok(notif);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @PutMapping("/{id}/confirmer")
    public ResponseEntity<?> confirmer(@PathVariable Long id) {
        try {
            Notification notif = notificationService.confirmerNotification(id);
            return ResponseEntity.ok(notif);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> supprimer(@PathVariable Long id) {
        try {
            notificationService.supprimerNotification(id);
            return ResponseEntity.ok().build();
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @PostMapping("/test/declencher-notifs-jour")
    public ResponseEntity<?> declencherTest() {
        notificationService.declencherManuellement();
        return ResponseEntity.ok("Notifications du jour déclenchées.");
    }

    @PostMapping("/test/terminer-trajets")
    public ResponseEntity<?> testerTerminaison() {
        notificationService.traiterTrajetsTermines();
        return ResponseEntity.ok("Job de terminaison déclenché.");
    }

    @GetMapping("/utilisateur/{utilisateurId}")
    public List<NotificationDto> getNotifications(@PathVariable Long utilisateurId) {
        return notificationService.getNotificationsByUtilisateur(utilisateurId)
                .stream().map(NotificationDto::from).toList();
    }

    @GetMapping("/utilisateur/{utilisateurId}/non-lues")
    public List<NotificationDto> getNotificationsNonLues(@PathVariable Long utilisateurId) {
        return notificationService.getNotificationsNonLues(utilisateurId)
                .stream().map(NotificationDto::from).toList();
    }
}