package com.firstapp.courvoiturage.book.DTO;

import lombok.Data;

@Data
public class CookiePreferenceDto {
    private String anonymousId;
    private boolean essential = true;
    private boolean analytics;
    private boolean marketing;
}