package com.firstapp.courvoiturage.book.DTO;

import com.firstapp.courvoiturage.book.entity.TypeNotification;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class NotificationCreateDto {

    @NotNull(message = "L'identifiant du destinataire est obligatoire")
    private Long destinataireId;

    private Long trajetId;

    @NotNull(message = "Le type de notification est obligatoire")
    private TypeNotification type;
    private Long reservationId;

    @NotNull(message = "Le message est obligatoire")
    private String message;
}