package com.firstapp.courvoiturage.book.DTO;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class GroupeDto {
    private Long id;
    private String nom;
    private LocalDateTime dateCreation;
    private Long trajetId;
    private Long adminId;
    private String adminNom;
    private String adminPrenom;
    private List<MembreDto> membres;
}