package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.service.EconomiesService;
import com.firstapp.courvoiturage.book.service.UtilisateurCourantService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class EconomiesController {

    private final EconomiesService economiesService;
    private final UtilisateurCourantService utilisateurCourant;

    /** 🌱 Mes économies et le CO₂ évité (utilisateur connecté). */
    @GetMapping("/economies")
    public Map<String, Object> mesEconomies() {
        return economiesService.pour(utilisateurCourant.get());
    }

    /** 💰 Mes revenus de conducteur, mois par mois. */
    @GetMapping("/revenus")
    public java.util.List<Map<String, Object>> mesRevenus() {
        return economiesService.revenusParMois(utilisateurCourant.get());
    }
}
