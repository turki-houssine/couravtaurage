package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.StatutTrajet;
import com.firstapp.courvoiturage.book.entity.Trajet;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface TrajetRepository extends JpaRepository<Trajet, Long> {

    List <Trajet> findByConducteurId(Long conducteurId);
    List<Trajet> findByDateDepartBetween(LocalDateTime debut, LocalDateTime fin);
    List<Trajet> findByDateArriveeBeforeAndAvisDemandeFalse(LocalDateTime date);
    @Query("SELECT t FROM Trajet t WHERE t.dateArrivee < :now AND t.statut != 'TERMINE'")
    List<Trajet> findTrajetsATerminer(@Param("now") LocalDateTime now);
    List<Trajet> findByConducteurIdNot(Long conducteurId);
    List<Trajet> findByStatut(StatutTrajet statut);
    List<Trajet> findByVehiculeId(Long vehiculeId);

    // 🔁 Trajets réguliers : les prochaines dates d'une même série
    List<Trajet> findBySerieIdAndDateDepartAfterOrderByDateDepartAsc(String serieId, LocalDateTime apres);

    // 🎉 Trajets vers un événement
    List<Trajet> findByEvenementIdAndDateDepartAfterOrderByDateDepartAsc(Long evenementId, LocalDateTime apres);
    @Query("SELECT CAST(t.dateDepart AS LocalDate), COUNT(t) FROM Trajet t " +
            "WHERE t.dateDepart >= :depuis " +
            "GROUP BY CAST(t.dateDepart AS LocalDate) ORDER BY CAST(t.dateDepart AS LocalDate)")
    List<Object[]> trajetsParJour(@Param("depuis") LocalDateTime depuis);

}