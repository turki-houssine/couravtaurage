package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.Notification;
import com.firstapp.courvoiturage.book.entity.TypeNotification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByDestinataireIdOrderByDateCreationDesc(Long destinataireId);
    List<Notification> findByDestinataireIdAndLuOrderByDateCreationDesc(Long destinataireId, boolean lu);

    // 👇 AJOUTE
    @Modifying // 👈 Indispensable pour les requêtes de mise à jour/suppression
    @Query("DELETE FROM Notification n WHERE n.trajet.id = :trajetId") // 👈 Requête explicite
    void deleteByTrajetId(@Param("trajetId") Long trajetId);
    boolean existsByDestinataireIdAndTrajetIdAndType(
            Long destinataireId,
            Long trajetId,
            TypeNotification type
    );
    void deleteByDestinataireId(Long destinataireId);
    void deleteByReservationIdAndType(Long reservationId, TypeNotification type);
}