package com.firstapp.courvoiturage.book.controller;

import com.firstapp.courvoiturage.book.DTO.AssistantBoostDto;
import com.firstapp.courvoiturage.book.service.AssistantBoostService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
@RequestMapping("/api/assistant/boost")
@RequiredArgsConstructor
public class Assistantboostcontroller {

    private final AssistantBoostService boostService;

    /** Tout ce dont la page a besoin : offre + compteurs + quota. */
    @GetMapping
    public AssistantBoostDto.Infos infos(Principal principal) {
        return boostService.infos(principal.getName());
    }

    /** Achète N packs de +10 messages au prix de l'offre en cours. */
    @PostMapping("/acheter")
    public AssistantBoostDto.AchatReponse acheter(Principal principal,
                                                  @RequestBody AssistantBoostDto.AchatRequest requete) {
        return boostService.acheter(principal.getName(), requete.offreId(), requete.nombrePacks());
    }
}