package com.firstapp.courvoiturage.book.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Data
public class Groupe {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nom;

    private LocalDateTime dateCreation;

    // Un groupe correspond à UN SEUL trajet
    @OneToOne
    @JoinColumn(name = "trajet_id", unique = true)
    private Trajet trajet;

    // L'admin du groupe = le conducteur du trajet
    @ManyToOne
    @JoinColumn(name = "admin_id")
    private Utilisateur admin;

    @ManyToMany
    @JoinTable(
            name = "groupe_membres",
            joinColumns = @JoinColumn(name = "groupe_id"),
            inverseJoinColumns = @JoinColumn(name = "utilisateur_id")
    )
    @JsonIgnore
    private List<Utilisateur> membres = new ArrayList<>();

    @PrePersist
    public void prePersist() {
        if (this.dateCreation == null) {
            this.dateCreation = LocalDateTime.now();
        }
    }
}