package com.firstapp.courvoiturage.book.DTO;

import com.firstapp.courvoiturage.book.entity.MethodePaiement;
import com.firstapp.courvoiturage.book.entity.StatutPaiement;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PaiementDto {

    private Long id;
    private Long utilisateurId;
    private Long trajetId;
    private Double montant;
    private StatutPaiement statut;
    private MethodePaiement methode;
    private String referenceTransaction;
    private LocalDateTime datePaiement;
}