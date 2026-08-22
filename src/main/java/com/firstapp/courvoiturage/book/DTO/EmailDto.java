package com.firstapp.courvoiturage.book.DTO;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmailDto {

    @Email(message = "votre esmail est invalide !!!")
    @NotBlank(message = "email est obligatoire!!!")
    private String email;

}
