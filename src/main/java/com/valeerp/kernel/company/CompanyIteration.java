package com.valeerp.kernel.company;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/** Ejecuta procesos de fondo en cada compañía que tiene registros en una tabla. */
@Component
public class CompanyIteration {

    private final JdbcTemplate jdbc;

    public CompanyIteration(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void forEachCompanyIn(String table, Runnable action) {
        List<Long> companies = jdbc.queryForList(
                "SELECT DISTINCT company_id FROM " + table + " WHERE company_id IS NOT NULL", Long.class);
        for (Long companyId : companies) {
            CompanyContext.run(companyId, action);
        }
    }
}
