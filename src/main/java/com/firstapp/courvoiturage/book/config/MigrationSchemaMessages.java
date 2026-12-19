package com.firstapp.courvoiturage.book.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.List;

/**
 * 1) Les nouveaux types de message (IMAGE, VIDEO, APPEL) ne passent pas dans les tables existantes :
 *  - MySQL (local)       : Hibernate a créé type_message en ENUM('TEXTE','VOCAL')
 *  - PostgreSQL (Supabase): Hibernate a ajouté une contrainte CHECK (type_message in ('TEXTE','VOCAL'))
 * ddl-auto=update ne modifie pas ces colonnes, donc on le fait une fois au démarrage.
 * 2) Crée les index utiles s'ils n'existent pas encore.
 * Sans danger si c'est déjà fait.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MigrationSchemaMessages implements ApplicationRunner {

    private final DataSource dataSource;

    @Override
    public void run(ApplicationArguments args) {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        String produit;
        try (Connection c = dataSource.getConnection()) {
            produit = c.getMetaData().getDatabaseProductName().toLowerCase();
        } catch (Exception e) {
            log.warn("Migration type_message ignorée : {}", e.getMessage());
            return;
        }

        for (String table : List.of("message", "message_groupe")) {
            try {
                if (produit.contains("postgres")) {
                    List<String> contraintes = jdbc.queryForList(
                            "SELECT conname FROM pg_constraint WHERE conrelid = to_regclass(?) " +
                                    "AND contype = 'c' AND pg_get_constraintdef(oid) LIKE '%type_message%'",
                            String.class, table);
                    for (String nom : contraintes) {
                        jdbc.execute("ALTER TABLE " + table + " DROP CONSTRAINT IF EXISTS \"" + nom + "\"");
                        log.info("✅ Contrainte {} supprimée sur {} (nouveaux types de message)", nom, table);
                    }
                } else if (produit.contains("mysql") || produit.contains("mariadb")) {
                    String typeColonne = jdbc.queryForObject(
                            "SELECT COLUMN_TYPE FROM information_schema.COLUMNS " +
                                    "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = 'type_message'",
                            String.class, table);
                    if (typeColonne != null && typeColonne.toLowerCase().startsWith("enum")) {
                        jdbc.execute("ALTER TABLE " + table +
                                " MODIFY COLUMN type_message VARCHAR(20) NOT NULL DEFAULT 'TEXTE'");
                        log.info("✅ Colonne {}.type_message passée en VARCHAR(20)", table);
                    }
                }
            } catch (Exception e) {
                log.warn("Migration type_message sur {} ignorée : {}", table, e.getMessage());
            }
        }

        // Nouveau type de notification (ALERTE_TRAJET) : même problème sur notification.type
        try {
            if (produit.contains("postgres")) {
                for (String nom : jdbc.queryForList(
                        "SELECT conname FROM pg_constraint WHERE conrelid = to_regclass('notification') " +
                                "AND contype = 'c' AND pg_get_constraintdef(oid) LIKE '%NOUVEAU_MESSAGE%'", String.class)) {
                    jdbc.execute("ALTER TABLE notification DROP CONSTRAINT IF EXISTS \"" + nom + "\"");
                    log.info("✅ Contrainte {} supprimée sur notification", nom);
                }
            } else if (produit.contains("mysql") || produit.contains("mariadb")) {
                String typeColonne = jdbc.queryForObject(
                        "SELECT COLUMN_TYPE FROM information_schema.COLUMNS " +
                                "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'notification' AND COLUMN_NAME = 'type'",
                        String.class);
                if (typeColonne != null && typeColonne.toLowerCase().startsWith("enum")) {
                    jdbc.execute("ALTER TABLE notification MODIFY COLUMN type VARCHAR(50)");
                    log.info("✅ Colonne notification.type passée en VARCHAR(50)");
                }
            }
        } catch (Exception e) {
            log.warn("Migration notification.type ignorée : {}", e.getMessage());
        }

        // Index : accélèrent les recherches les plus fréquentes (conversations, non lus, notifications, appels)
        boolean postgres = produit.contains("postgres");
        creerIndex(jdbc, postgres, "idx_message_conversation", "message", "expediteur_id, destinataire_id, id");
        creerIndex(jdbc, postgres, "idx_message_destinataire_lu", "message", "destinataire_id, est_lu");
        creerIndex(jdbc, postgres, "idx_message_groupe_groupe", "message_groupe", "groupe_id, date_envoi");
        creerIndex(jdbc, postgres, "idx_notification_destinataire", "notification", "destinataire_id, date_creation");
        creerIndex(jdbc, postgres, "idx_appel_destinataire_statut", "appel", "destinataire_id, statut");
        creerIndex(jdbc, postgres, "idx_appel_appelant_statut", "appel", "appelant_id, statut");
    }

    private void creerIndex(JdbcTemplate jdbc, boolean postgres, String nom, String table, String colonnes) {
        try {
            if (postgres) {
                jdbc.execute("CREATE INDEX IF NOT EXISTS " + nom + " ON " + table + " (" + colonnes + ")");
            } else {
                Integer existe = jdbc.queryForObject(
                        "SELECT COUNT(*) FROM information_schema.STATISTICS " +
                                "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND INDEX_NAME = ?",
                        Integer.class, table, nom);
                if (existe != null && existe > 0) return;
                jdbc.execute("CREATE INDEX " + nom + " ON " + table + " (" + colonnes + ")");
            }
            log.info("✅ Index {} prêt sur {}", nom, table);
        } catch (Exception e) {
            log.warn("Index {} ignoré : {}", nom, e.getMessage());
        }
    }
}
