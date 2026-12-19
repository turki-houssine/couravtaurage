package com.firstapp.courvoiturage.book.entity;

import jakarta.persistence.*;
import lombok.Data;

/** Petits réglages internes gardés en base (ex. les clés VAPID des notifications push). */
@Entity
@Table(name = "parametre_app")
@Data
public class ParametreApp {
    @Id
    @Column(length = 100)
    private String cle;

    @Column(columnDefinition = "TEXT")
    private String valeur;
}
