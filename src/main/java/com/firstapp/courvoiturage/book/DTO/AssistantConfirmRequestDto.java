package com.firstapp.courvoiturage.book.DTO;

import lombok.Data;

@Data
public class AssistantConfirmRequestDto {
    private Long conversationId;
    private String actionId;
    private boolean confirmer;
}