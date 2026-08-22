package com.firstapp.courvoiturage.book.DTO;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class CguAcceptanceDto {
    private String anonymousId;
    private String version;
    private boolean accepte;
    private LocalDateTime dateAcceptation;
}