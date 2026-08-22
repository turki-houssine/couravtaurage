package com.firstapp.courvoiturage.book.DTO;

import java.math.BigDecimal;

public record TrajetAvecPrixDto(
        TrajetDto trajet,
        double distanceSegmentKm,
        double distanceTotaleKm,
        BigDecimal prixEstime
) {}