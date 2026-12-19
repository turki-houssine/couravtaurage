package com.firstapp.courvoiturage.book.repository;

import com.firstapp.courvoiturage.book.entity.PageVue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface PageVueRepository extends JpaRepository<PageVue, Long> {

    @Query("SELECT p.page, COUNT(p) FROM PageVue p GROUP BY p.page ORDER BY COUNT(p) DESC")
    List<Object[]> pagesPlusVisitees();

    // Native : DATE() fonctionne sur MySQL, MariaDB et PostgreSQL
    @Query(value = "SELECT DATE(date_vue) AS jour, COUNT(*) FROM page_vue " +
            "WHERE date_vue >= :depuis GROUP BY DATE(date_vue) ORDER BY jour",
            nativeQuery = true)
    List<Object[]> visitesParJour(@Param("depuis") LocalDateTime depuis);
}