package com.firstapp.courvoiturage.book.service;

import com.firstapp.courvoiturage.book.entity.Reservation;
import com.firstapp.courvoiturage.book.entity.StatutReservation;
import com.firstapp.courvoiturage.book.entity.Trajet;
import com.firstapp.courvoiturage.book.entity.Utilisateur;
import com.firstapp.courvoiturage.book.repository.ReservationRepository;
import com.firstapp.courvoiturage.book.repository.TrajetRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 🌱 Économies et CO₂ évité grâce au covoiturage (estimations).
 * - Coût d'un trajet seul en voiture : ~0,20 DT/km (carburant + usure).
 * - Une voiture de moins sur la route : ~0,12 kg de CO₂ évité par km.
 * - Distance routière ≈ distance à vol d'oiseau × 1,25.
 */
@Service
@RequiredArgsConstructor
public class EconomiesService {

    private static final double COUT_SEUL_DT_PAR_KM = 0.20;
    private static final double CO2_KG_PAR_KM = 0.12;
    private static final double FACTEUR_ROUTE = 1.25;

    private final ReservationRepository reservationRepository;
    private final TrajetRepository trajetRepository;

    @Transactional(readOnly = true)
    public Map<String, Object> pour(Utilisateur moi) {
        LocalDateTime maintenant = LocalDateTime.now();

        // 🧍 Comme passager
        int trajetsPassager = 0;
        double kmPassager = 0, economiePassager = 0, co2Passager = 0;
        for (Reservation r : reservationRepository.findByPassagerId(moi.getId())) {
            if (!effectuee(r, maintenant)) continue;
            double km = distanceRouteKm(r.getTrajet());
            if (km <= 0) continue;
            double paye = r.getPrix() != null ? r.getPrix().doubleValue()
                    : prix(r.getTrajet()) * Math.max(1, r.getNombrePlaces());
            trajetsPassager++;
            kmPassager += km;
            economiePassager += Math.max(0, km * COUT_SEUL_DT_PAR_KM * Math.max(1, r.getNombrePlaces()) - paye);
            co2Passager += km * CO2_KG_PAR_KM;
        }

        // 🚗 Comme conducteur
        int trajetsConducteur = 0, passagersTransportes = 0;
        double gains = 0, co2Conducteur = 0;
        {
            for (Trajet t : trajetRepository.findByConducteurId(moi.getId())) {
                if (t.getDateDepart() == null || t.getDateDepart().isAfter(maintenant)) continue;
                int passagers = 0;
                double recu = 0;
                for (Reservation r : reservationRepository.findByTrajetId(t.getId())) {
                    if (!effectuee(r, maintenant)) continue;
                    passagers += Math.max(1, r.getNombrePlaces());
                    recu += r.getPrix() != null ? r.getPrix().doubleValue() : prix(t) * Math.max(1, r.getNombrePlaces());
                }
                if (passagers == 0) continue;
                trajetsConducteur++;
                passagersTransportes += passagers;
                gains += recu;
                co2Conducteur += distanceRouteKm(t) * CO2_KG_PAR_KM * passagers;
            }
        }

        Map<String, Object> r = new LinkedHashMap<>();
        r.put("trajetsPassager", trajetsPassager);
        r.put("kmPassager", Math.round(kmPassager));
        r.put("economiePassagerDt", arrondi(economiePassager));
        r.put("trajetsConducteur", trajetsConducteur);
        r.put("passagersTransportes", passagersTransportes);
        r.put("gainsConducteurDt", arrondi(gains));
        r.put("co2EviteKg", Math.round(co2Passager + co2Conducteur));
        return r;
    }

    private static boolean effectuee(Reservation r, LocalDateTime maintenant) {
        if (r.getTrajet() == null) return false;
        if (r.getStatut() == StatutReservation.TERMINE) return true;
        return r.getStatut() == StatutReservation.CONFIRME
                && r.getTrajet().getDateDepart() != null
                && r.getTrajet().getDateDepart().isBefore(maintenant);
    }

    private static double prix(Trajet t) {
        BigDecimal p = t.getPrixParPlace();
        return p == null ? 0 : p.doubleValue();
    }

    private static double distanceRouteKm(Trajet t) {
        if (t == null || t.getLatDepart() == null || t.getLngDepart() == null
                || t.getLatArrivee() == null || t.getLngArrivee() == null) return 0;
        double r = 6371.0;
        double dLat = Math.toRadians(t.getLatArrivee() - t.getLatDepart());
        double dLng = Math.toRadians(t.getLngArrivee() - t.getLngDepart());
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(t.getLatDepart())) * Math.cos(Math.toRadians(t.getLatArrivee()))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * r * Math.asin(Math.sqrt(a)) * FACTEUR_ROUTE;
    }

    private static double arrondi(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    /** 💰 Revenus du conducteur par mois (6 derniers mois) : gains, passagers, trajets, km. */
    @Transactional(readOnly = true)
    public java.util.List<Map<String, Object>> revenusParMois(Utilisateur moi) {
        LocalDateTime maintenant = LocalDateTime.now();
        java.time.YearMonth courant = java.time.YearMonth.from(maintenant);
        Map<java.time.YearMonth, double[]> mois = new java.util.TreeMap<>();
        for (int i = 5; i >= 0; i--) mois.put(courant.minusMonths(i), new double[4]); // gains, passagers, trajets, km
        for (Trajet t : trajetRepository.findByConducteurId(moi.getId())) {
            if (t.getDateDepart() == null || t.getDateDepart().isAfter(maintenant)) continue;
            double[] m = mois.get(java.time.YearMonth.from(t.getDateDepart()));
            if (m == null) continue;
            int passagers = 0;
            double recu = 0;
            for (Reservation r : reservationRepository.findByTrajetId(t.getId())) {
                if (!effectuee(r, maintenant) || Boolean.TRUE.equals(r.getAbsent())) continue;
                passagers += Math.max(1, r.getNombrePlaces());
                recu += r.getPrix() != null ? r.getPrix().doubleValue() : prix(t) * Math.max(1, r.getNombrePlaces());
            }
            if (passagers == 0) continue;
            m[0] += recu;
            m[1] += passagers;
            m[2] += 1;
            m[3] += distanceRouteKm(t);
        }
        java.util.List<Map<String, Object>> out = new java.util.ArrayList<>();
        mois.forEach((ym, v) -> {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("mois", ym.toString());
            r.put("gainsDt", arrondi(v[0]));
            r.put("passagers", (int) v[1]);
            r.put("trajets", (int) v[2]);
            r.put("km", Math.round(v[3]));
            out.add(r);
        });
        return out;
    }
}
