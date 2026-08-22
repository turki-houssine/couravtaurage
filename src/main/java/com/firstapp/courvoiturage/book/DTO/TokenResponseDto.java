package com.firstapp.courvoiturage.book.DTO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TokenResponseDto {
    private String accessToken;
    private String refreshToken;
    private String email;
    private String role;
    private long expiresIn; // durée de vie de l'access token en millisecondes, utile pour le frontend
}