package com.firstapp.courvoiturage.book.service;

import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Service
public class GeocodingService {

    private final RestTemplate restTemplate = new RestTemplate();

    // Cache : un lieu déjà cherché est renvoyé tout de suite (7 jours, 2000 lieux max)
    private final CacheMemoire<double[]> cache = new CacheMemoire<>(2000, Duration.ofDays(7));

    public double[] geocoder(String requete) {
        String cle = CacheMemoire.cle(requete);
        double[] enCache = cache.lire(cle);
        if (enCache != null) {
            return enCache.clone();
        }
        double[] resultat = geocoderSansCache(requete);
        cache.ecrire(cle, resultat.clone());
        return resultat;
    }

    private double[] geocoderSansCache(String requete) {
        URI uri = UriComponentsBuilder
                .fromUriString("https://nominatim.openstreetmap.org/search")
                .queryParam("q", requete)
                .queryParam("format", "json")
                .queryParam("limit", 5)
                .queryParam("countrycodes", "tn")
                .build()
                .encode()
                .toUri();

        System.out.println("URI APPELÉE : " + uri);

        HttpHeaders headers = new HttpHeaders();
        headers.set("User-Agent", "CourvoiturageISETKelibia/1.0 (tirkihoussel@gmail.com)");
        HttpEntity<Void> entity = new HttpEntity<>(headers);

        try {
            ResponseEntity<List> response = restTemplate.exchange(
                    uri, HttpMethod.GET, entity, List.class);

            System.out.println("NOMINATIM STATUS : " + response.getStatusCode());
            System.out.println("NOMINATIM BODY : " + response.getBody());

            List<Map<String, Object>> resultats = response.getBody();
            if (resultats == null || resultats.isEmpty()) {
                throw new RuntimeException("Lieu introuvable : " + requete);
            }

            // 👇 On essaie D'ABORD uniquement les résultats "place" (ville, village...)
            // qui donnent des coordonnées précises du centre habité.
            // On ne se rabat sur "boundary" (zone administrative, ex: gouvernorat)
            // QUE si aucun résultat "place" n'existe, car son centroïde peut être
            // décalé loin du vrai centre-ville (ex: "Tunis" pouvait retourner
            // le gouvernorat au lieu de la ville, faussant tous les calculs).
            Map<String, Object> meilleur = resultats.stream()
                    .filter(r -> "place".equals(r.get("class")))
                    .max((a, b) -> Double.compare(
                            scoreResultat(a, requete), scoreResultat(b, requete)))
                    .orElseGet(() -> resultats.stream()
                            .filter(r -> "boundary".equals(r.get("class")))
                            .max((a, b) -> Double.compare(
                                    scoreResultat(a, requete), scoreResultat(b, requete)))
                            .orElseGet(() -> resultats.stream()
                                    .max((a, b) -> Double.compare(
                                            scoreResultat(a, requete), scoreResultat(b, requete)))
                                    .orElse(resultats.get(0))
                            )
                    );

            double lat = Double.parseDouble((String) meilleur.get("lat"));
            double lng = Double.parseDouble((String) meilleur.get("lon"));

            System.out.println("LIEU CHOISI : " + meilleur.get("display_name")
                    + " (class=" + meilleur.get("class")
                    + ", score=" + scoreResultat(meilleur, requete) + ")");

            return new double[]{lat, lng};

        } catch (HttpClientErrorException e) {
            System.out.println("ERREUR HTTP NOMINATIM : " + e.getStatusCode() + " - " + e.getResponseBodyAsString());
            throw new RuntimeException("Erreur géocodage (HTTP " + e.getStatusCode() + ") : " + requete);
        }
    }

    private double parseImportance(Map<String, Object> resultat) {
        Object imp = resultat.get("importance");
        if (imp == null) return 0.0;
        if (imp instanceof Number) return ((Number) imp).doubleValue();
        try {
            return Double.parseDouble(imp.toString());
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    // Combine importance Nominatim + bonus de pertinence texte
    // (si des mots de la requête apparaissent dans le display_name du résultat)
    private double scoreResultat(Map<String, Object> resultat, String requeteOriginale) {
        double importance = parseImportance(resultat);

        Object displayNameObj = resultat.get("display_name");
        String displayName = displayNameObj != null ? displayNameObj.toString().toLowerCase() : "";
        String requeteLower = requeteOriginale.toLowerCase();

        double bonusTexte = 0.0;
        for (String mot : requeteLower.split("[,\\s]+")) {
            if (mot.length() > 2 && displayName.contains(mot)) {
                bonusTexte += 0.15;
            }
        }

        return importance + bonusTexte;
    }
}