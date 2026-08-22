package com.firstapp.courvoiturage.book.DTO;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResetPasswordDto {
    private String token;
    private String nouveauMotDePasse;
}