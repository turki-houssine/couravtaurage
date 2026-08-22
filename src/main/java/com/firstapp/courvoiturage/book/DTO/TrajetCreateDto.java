package com.firstapp.courvoiturage.book.DTO;

import com.firstapp.courvoiturage.book.entity.StatutTrajet;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
@Data
public class TrajetCreateDto {
    private String villeDepart;
    private Double latDepart;
    private Double lngDepart;
    private String villeArrivee;
    private Double latArrivee;
    private Double lngArrivee;
    private LocalDateTime dateDepart;
    private LocalDateTime dateArrivee;
    private BigDecimal prixParPlace;
    private int placesDisponibles;
    private StatutTrajet statut;
    private String description;
    private Long conducteurId;
    private Long vehiculeId;
    
}