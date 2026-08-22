package com.firstapp.courvoiturage.book.DTO;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MessageUpdateDto {

    @NotBlank(message = "Le message ne peut pas être vide")
    private String contenu;
}