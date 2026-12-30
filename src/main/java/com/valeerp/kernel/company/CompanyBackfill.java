package com.valeerp.kernel.company;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Table;
import jakarta.persistence.metamodel.EntityType;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.TreeSet;

/**
 * Asigna la compañía por defecto de identidad a las filas sin compañía antes de que
 * corran los inicializadores de la aplicación.
 */
@Component
public class CompanyBackfill implements SmartInitializingSingleton {

    private final JdbcTemplate jdbc;
    private final EntityManagerFactory entityManagerFactory;
    private final DefaultCompanyResolver defaultCompany;
    private final LegacyCompanyMigration legacyMigration;

    public CompanyBackfill(JdbcTemplate jdbc, EntityManagerFactory entityManagerFactory,
                           DefaultCompanyResolver defaultCompany, LegacyCompanyMigration legacyMigration) {
        this.jdbc = jdbc;
        this.entityManagerFactory = entityManagerFactory;
        this.defaultCompany = defaultCompany;
        this.legacyMigration = legacyMigration;
    }

    @Override
    public void afterSingletonsInstantiated() {
        Long defaultCompanyId = defaultCompany.require();
        legacyMigration.migrate(defaultCompanyId);
        TreeSet<String> tables = new TreeSet<>();
        for (EntityType<?> entity : entityManagerFactory.getMetamodel().getEntities()) {
            Class<?> type = entity.getJavaType();
            Table table = type.getAnnotation(Table.class);
            if (table != null && CompanyOwned.class.isAssignableFrom(type)) {
                tables.add(table.name());
            }
        }
        tables.add("outbox_messages");
        tables.add("inbox_events");
        for (String table : tables) {
            jdbc.update("UPDATE " + table + " SET company_id = ? WHERE company_id IS NULL", defaultCompanyId);
        }
    }
}
