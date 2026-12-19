package com.firstapp.courvoiturage.book.DTO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** Position GPS du conducteur pendant un trajet (gardée en mémoire, jamais en base). */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PositionDto {
    private Long trajetId;
    private double lat;
    private double lng;
    private Double vitesse;   // km/h
    private Double cap;       // direction en degrés (0 = nord)
    private Double precision; // en mètres
    private LocalDateTime date;
}
