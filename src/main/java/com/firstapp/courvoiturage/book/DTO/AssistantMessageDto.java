// AssistantMessageDto.java
package com.firstapp.courvoiturage.book.DTO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AssistantMessageDto {
    private String role;      // "USER" ou "ASSISTANT" uniquement (jamais TOOL exposé au frontend)
    private String contenu;
    private LocalDateTime dateEnvoi;
}