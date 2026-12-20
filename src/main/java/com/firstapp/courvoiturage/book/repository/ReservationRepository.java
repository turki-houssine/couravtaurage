package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.Reservation;
import com.firstapp.courvoiturage.book.entity.StatutReservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ReservationRepository extends JpaRepository<Reservation,Long> {
    List<Reservation> findByTrajetId(Long trajetId);
    @Modifying
    @Query("DELETE FROM Reservation r WHERE r.trajet.id = :trajetId")
    void deleteByTrajetId(@Param("trajetId") Long trajetId);
    List<Reservation> findByTrajetIdAndStatut(Long trajetId, String statut);
    void deleteByPassagerId(Long passagerId);
    List<Reservation> findByPassagerId(Long passagerId);

    List<Reservation> findByStatutAndTrajet_DateDepartBefore(StatutReservation statut, LocalDateTime date);
    long countByTrajet_Conducteur_IdAndStatutIn(Long conducteurId, List<StatutReservation> statuts);
    long countByPassagerIdAndStatut(Long passagerId, StatutReservation statut);
    long countByStatut(StatutReservation statut);

    // 🔁 Toutes les réservations d'un même abonnement
    java.util.List<Reservation> findByAbonnementId(String abonnementId);

    // 🚗 Passagers ayant déjà voyagé avec ce conducteur sur ce trajet
    @Query("SELECT DISTINCT r.passager FROM Reservation r WHERE r.trajet.conducteur.id = :conducteurId " +
            "AND LOWER(r.trajet.villeDepart) = LOWER(:depart) AND LOWER(r.trajet.villeArrivee) = LOWER(:arrivee) " +
            "AND r.statut IN (com.firstapp.courvoiturage.book.entity.StatutReservation.CONFIRME, " +
            "com.firstapp.courvoiturage.book.entity.StatutReservation.TERMINE)")
    java.util.List<com.firstapp.courvoiturage.book.entity.Utilisateur> anciensPassagersDuTrajet(
            @org.springframework.data.repository.query.Param("conducteurId") Long conducteurId,
            @org.springframework.data.repository.query.Param("depart") String depart,
            @org.springframework.data.repository.query.Param("arrivee") String arrivee);

    // 📊 Statistiques admin
    @org.springframework.data.jpa.repository.Query("SELECT CAST(r.dateReservation AS LocalDate), COUNT(r) FROM Reservation r " +
            "WHERE r.dateReservation >= :depuis " +
            "GROUP BY CAST(r.dateReservation AS LocalDate) ORDER BY CAST(r.dateReservation AS LocalDate)")
    java.util.List<Object[]> reservationsParJour(@org.springframework.data.repository.query.Param("depuis") java.time.LocalDateTime depuis);




}
