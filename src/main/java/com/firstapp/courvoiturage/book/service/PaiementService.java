package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.DTO.PaiementDto;
import com.firstapp.courvoiturage.book.DTO.PaiementRequestDto;

import java.util.List;

public interface PaiementService {

    PaiementDto creerPaiement(PaiementRequestDto requestDto);

    PaiementDto getPaiementById(Long id);

    List<PaiementDto> getPaiementsByUtilisateur(Long utilisateurId);

    List<PaiementDto> getAllPaiements();

    PaiementDto rembourserPaiement(Long id);
}