package com.firstapp.courvoiturage.book.entity;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ContactInfoResponse {

    private String adresse;
    private String email;
    private String telephone;
    private String horaires;
    private String telephoneUrgence;
    private boolean urgenceEnLigne;

    public ContactInfoResponse() {}

    public ContactInfoResponse(String adresse, String email, String telephone,
                               String horaires, String telephoneUrgence, boolean urgenceEnLigne) {
        this.adresse = adresse;
        this.email = email;
        this.telephone = telephone;
        this.horaires = horaires;
        this.telephoneUrgence = telephoneUrgence;
        this.urgenceEnLigne = urgenceEnLigne;
    }


}