package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.entity.PageVue;
import com.firstapp.courvoiturage.book.entity.StatutReservation;
import com.firstapp.courvoiturage.book.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

@CrossOrigin(origins = "http://localhost:4200")
@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatsController {

    private static final Set<String> PAGES_AUTORISEES = Set.of(
            "accueil", "search", "profile", "panier", "paiement", "detail", "trips",
            "messanger", "notifications", "admin", "frends", "reservations",
            "carte", "donnees", "contact", "cookies", "cgu", "premium",
            "assistant", "statistiques");

    private final PageVueRepository pageVueRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final TrajetRepository trajetRepository;
    private final ReservationRepository reservationRepository;
    private final com.firstapp.courvoiturage.book.service.SignalementService signalementService;

    @PostMapping("/page-vue")
    public ResponseEntity<Void> enregistrer(@RequestBody Map<String, String> body,
                                            Authentication auth) {
        String page = body.get("page");
        if (page == null || !PAGES_AUTORISEES.contains(page)) {
            return ResponseEntity.badRequest().build();
        }

        PageVue v = new PageVue();
        v.setPage(page);

        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            utilisateurRepository.findByEmail(auth.getName())
                    .ifPresent(u -> v.setUtilisateurId(u.getId()));
        }

        pageVueRepository.save(v);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/admin")
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasAuthority('SUPER_ADMIN') or hasAuthority('ROLE_SUPER_ADMIN')")
    public Map<String, Object> statsAdmin() {
        LocalDateTime depuis = LocalDateTime.now().minusDays(30).toLocalDate().atStartOfDay();

        Map<String, Object> r = new LinkedHashMap<>();
        r.put("totalUtilisateurs", utilisateurRepository.count());
        r.put("totalTrajets", trajetRepository.count());
        r.put("trajetsTermines", reservationRepository.countByStatut(StatutReservation.TERMINE));
        r.put("pagesPlusVisitees", versListe(pageVueRepository.pagesPlusVisitees(), "page"));
        r.put("visitesParJour", versListe(pageVueRepository.visitesParJour(depuis), "jour"));
        r.put("trajetsParJour", versListe(trajetRepository.trajetsParJour(depuis), "jour"));
        // 📊 Croissance de l'app
        r.put("inscriptionsParJour", versListe(utilisateurRepository.inscriptionsParJour(depuis.toLocalDate()), "jour"));
        r.put("reservationsParJour", versListe(reservationRepository.reservationsParJour(depuis), "jour"));
        r.put("reservationsConfirmees", reservationRepository.countByStatut(StatutReservation.CONFIRME));
        r.put("inscrits7Jours", utilisateurRepository.countByDateInscriptionAfter(java.time.LocalDate.now().minusDays(7)));
        r.put("signalementsEnAttente", signalementService.enAttente());
        return r;
    }

    // Transforme [clé, nombre] en {"clé": "...", "nombre": 12}
    private List<Map<String, Object>> versListe(List<Object[]> lignes, String nomCle) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object[] l : lignes) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put(nomCle, String.valueOf(l[0]));
            m.put("nombre", ((Number) l[1]).longValue());
            out.add(m);
        }
        return out;
    }
}