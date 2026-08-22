package com.firstapp.courvoiturage.book.DTO;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class UtulisateurLoginDto {
    @Email(message = "votre esmail est invalide !!!")
    @NotBlank(message = "email est obligatoire!!!")
    private String email;
    @NotBlank(message = "le mot de passe   est obligatoire !!!")
    private String motDePasse;
}
