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
 * Les nouveaux types de message (IMAGE, VIDEO, APPEL) ne passent pas dans les tables existantes :
 *  - MySQL (local)       : Hibernate a créé type_message en ENUM('TEXTE','VOCAL')
 *  - PostgreSQL (Supabase): Hibernate a ajouté une contrainte CHECK (type_message in ('TEXTE','VOCAL'))
 * ddl-auto=update ne modifie pas ces colonnes, donc on le fait une fois au démarrage.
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
    }
}
