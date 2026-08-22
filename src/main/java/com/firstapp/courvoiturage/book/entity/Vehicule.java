
package com.firstapp.courvoiturage.book.entity;
import com.fasterxml.jackson.annotation.JsonBackReference;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import lombok.Data;




@Entity
@Data
public class Vehicule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String marque;
    private String modele;
    private String couleur;
    private String immatriculation;
    private int nombrePlaces;
    private String photoUrl;

    @ManyToOne
    @JoinColumn(name = "utilisateur_id")

    private Utilisateur proprietaire;
    @Column
    private Integer annee;
}
