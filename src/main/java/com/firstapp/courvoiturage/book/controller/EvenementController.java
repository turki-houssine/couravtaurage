package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.DTO.TrajetDto;
import com.firstapp.courvoiturage.book.entity.Evenement;
import com.firstapp.courvoiturage.book.repository.EvenementRepository;
import com.firstapp.courvoiturage.book.repository.TrajetRepository;
import com.firstapp.courvoiturage.book.service.TrajetService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

/** 🎉 Événements : la liste est publique, la gestion réservée aux administrateurs. */
@RestController
@RequestMapping("/api/evenements")
@RequiredArgsConstructor
public class EvenementController {

    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");
    private final EvenementRepository evenementRepository;
    private final TrajetRepository trajetRepository;
    private final TrajetService trajetService;

    /** Événements à venir, avec le nombre de trajets proposés. */
    @GetMapping
    public List<Map<String, Object>> aVenir() {
        LocalDateTime maintenant = LocalDateTime.now(TUNIS);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Evenement e : evenementRepository.findByDateGreaterThanEqualOrderByDateAsc(LocalDate.now(TUNIS))) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.getId());
            m.put("nom", e.getNom());
            m.put("ville", e.getVille());
            m.put("date", e.getDate().toString());
            m.put("emoji", e.getEmoji() == null ? "🎉" : e.getEmoji());
            m.put("nombreTrajets", trajetRepository.findByEvenementIdAndDateDepartAfterOrderByDateDepartAsc(e.getId(), maintenant).size());
            out.add(m);
        }
        return out;
    }

    /** Trajets proposés pour un événement. */
    @GetMapping("/{id}/trajets")
    public List<TrajetDto> trajets(@PathVariable Long id) {
        return trajetRepository.findByEvenementIdAndDateDepartAfterOrderByDateDepartAsc(id, LocalDateTime.now(TUNIS))
                .stream().map(trajetService::toDTO).toList();
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasAuthority('SUPER_ADMIN') or hasAuthority('ROLE_SUPER_ADMIN')")
    public ResponseEntity<?> creer(@RequestBody Evenement e) {
        if (e.getNom() == null || e.getNom().isBlank() || e.getVille() == null || e.getVille().isBlank() || e.getDate() == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Nom, ville et date sont obligatoires."));
        }
        e.setId(null);
        return ResponseEntity.ok(evenementRepository.save(e));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasAuthority('SUPER_ADMIN') or hasAuthority('ROLE_SUPER_ADMIN')")
    public ResponseEntity<?> supprimer(@PathVariable Long id) {
        evenementRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("ok", true));
    }
}
