package com.firstapp.courvoiturage.book.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "blacklist",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_blacklist_utilisateur_bloque",
                columnNames = {"utilisateur_id", "utilisateur_bloque_id"}
        )
)
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Blacklist {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "utilisateur_id", nullable = false)
    private Utilisateur utilisateur; // celui qui bloque

    @ManyToOne
    @JoinColumn(name = "utilisateur_bloque_id", nullable = false)
    private Utilisateur utilisateurBloque; // celui qui est bloqué

    private LocalDateTime dateBlocage = LocalDateTime.now();
}