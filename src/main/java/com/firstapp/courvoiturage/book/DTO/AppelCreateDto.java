package com.firstapp.courvoiturage.book.DTO;

import com.firstapp.courvoiturage.book.entity.TypeAppel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AppelCreateDto {
    private Long destinataireId;
    private TypeAppel type; // AUDIO ou VIDEO
}
