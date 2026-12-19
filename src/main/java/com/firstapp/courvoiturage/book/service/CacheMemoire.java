package com.firstapp.courvoiturage.book.service;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Petit cache en mémoire (sans dépendance) : garde les N dernières valeurs pendant une durée donnée.
 * Utilisé pour ne pas rappeler Nominatim / Gemini pour une recherche déjà faite.
 */
public class CacheMemoire<V> {

    private record Entree<V>(V valeur, long expireA) {}

    private final long dureeMs;
    private final Map<String, Entree<V>> donnees;

    public CacheMemoire(int tailleMax, Duration duree) {
        this.dureeMs = duree.toMillis();
        // LinkedHashMap en ordre d'accès = la plus ancienne entrée est supprimée quand c'est plein
        this.donnees = new LinkedHashMap<>(64, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Entree<V>> eldest) {
                return size() > tailleMax;
            }
        };
    }

    public static String cle(String... morceaux) {
        StringBuilder sb = new StringBuilder();
        for (String m : morceaux) {
            sb.append(m == null ? "" : m.trim().toLowerCase().replaceAll("\\s+", " ")).append('|');
        }
        return sb.toString();
    }

    public synchronized V lire(String cle) {
        Entree<V> e = donnees.get(cle);
        if (e == null) return null;
        if (e.expireA() < System.currentTimeMillis()) {
            donnees.remove(cle);
            return null;
        }
        return e.valeur();
    }

    public synchronized void ecrire(String cle, V valeur) {
        donnees.put(cle, new Entree<>(valeur, System.currentTimeMillis() + dureeMs));
    }

    /** Renvoie la valeur en cache, sinon la calcule (et la garde si elle n'est pas null). */
    public V obtenir(String cle, Supplier<V> calcul) {
        V v = lire(cle);
        if (v != null) return v;
        v = calcul.get();
        if (v != null) ecrire(cle, v);
        return v;
    }
}
