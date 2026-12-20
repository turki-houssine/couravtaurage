package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.service.ParrainageService;
import com.firstapp.courvoiturage.book.service.UtilisateurCourantService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/parrainage")
@RequiredArgsConstructor
public class ParrainageController {

    private final ParrainageService parrainageService;
    private final UtilisateurCourantService utilisateurCourant;

    /** Mon code, mon lien à partager et le nombre d'amis inscrits grâce à moi. */
    @GetMapping("/moi")
    public Map<String, Object> moi() {
        return parrainageService.monParrainage(utilisateurCourant.get());
    }
}
