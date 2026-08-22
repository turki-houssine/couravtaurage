package com.firstapp.courvoiturage.book.DTO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class VocalMessageCreateDto {
    private Long expediteurId;
    private Long destinataireId;
}