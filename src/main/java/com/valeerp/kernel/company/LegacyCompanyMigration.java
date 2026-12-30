package com.valeerp.kernel.company;

import com.valeerp.kernel.access.UserAccess;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Traslada una sola vez los company_id heredados, que eran ids de entidades legales,
 * al espacio de ids de compañía de identidad.
 */
@Component
public class LegacyCompanyMigration {

    private static final Logger LOG = LoggerFactory.getLogger(LegacyCompanyMigration.class);
    private static final List<String> LEGACY_TABLES = List.of(
            "pos_tickets", "pos_configs", "accounts_payable", "mass_vendor_payments", "cash_registers",
            "cash_bank_transfers", "bank_statements", "treasury_advances", "accounting_periods", "chart_accounts",
            "accounting_invoice_documents", "accounting_fixed_assets", "accounting_allocation_rules",
            "accounting_cost_centers", "accounting_payment_method_accounts", "accounting_budgets",
            "accounting_posting_accounts", "accounting_posting_toggles", "accounting_journal_entries_v2",
            "accounting_journals", "accounting_recurring_entries", "accounting_payments");

    /** Hijos que heredan la compañía de su agregado: tabla, clave foránea y padre. */
    private static final List<String[]> CHILDREN = List.of(
            new String[]{"accounts_payable_payments", "accounts_payable_id", "accounts_payable"},
            new String[]{"accounts_payable_installments", "accounts_payable_id", "accounts_payable"},
            new String[]{"cash_sessions", "cash_register_id", "cash_registers"},
            new String[]{"cash_movements", "cash_register_id", "cash_registers"},
            new String[]{"bank_statement_lines", "statement_id", "bank_statements"},
            new String[]{"accounting_payment_allocations", "payment_id", "accounting_payments"},
            new String[]{"accounting_journal_entry_lines", "journal_entry_id", "accounting_journal_entries_v2"},
            new String[]{"accounting_depreciation_charges", "asset_id", "accounting_fixed_assets"},
            new String[]{"pos_ticket_lines", "ticket_id", "pos_tickets"},
            new String[]{"pos_ticket_payments", "ticket_id", "pos_tickets"},
            new String[]{"pos_returns", "ticket_id", "pos_tickets"},
            new String[]{"pos_reversal_documents", "ticket_id", "pos_tickets"},
            new String[]{"pos_return_lines", "return_id", "pos_returns"},
            new String[]{"treasury_advance_applications", "advance_id", "treasury_advances"},
            new String[]{"mass_vendor_payment_lines", "batch_id", "mass_vendor_payments"});

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final DefaultCompanyResolver defaultCompany;
    private final Long legacyDefault;
    private final Map<Long, Long> configured;

    public LegacyCompanyMigration(JdbcTemplate jdbc, PlatformTransactionManager transactionManager,
                                  DefaultCompanyResolver defaultCompany,
                                  @Value("${valeerp.company.legacy-default-id}") Long legacyDefault,
                                  @Value("${valeerp.company.legacy-map:}") String legacyMap) {
        this.jdbc = jdbc;
        this.transaction = new TransactionTemplate(transactionManager);
        this.defaultCompany = defaultCompany;
        this.legacyDefault = legacyDefault;
        this.configured = parse(legacyMap);
    }

    public void migrate(Long identityDefault) {
        Integer applied = jdbc.queryForObject("SELECT COUNT(*) FROM legacy_company_map", Integer.class);
        if (applied != null && applied > 0) {
            return;
        }
        Set<Long> legacyIds = new TreeSet<>();
        for (String table : LEGACY_TABLES) {
            legacyIds.addAll(jdbc.queryForList("SELECT DISTINCT company_id FROM " + table
                    + " WHERE company_id IS NOT NULL", Long.class));
        }
        Map<Long, Long> mapping = resolve(legacyIds, identityDefault);
        transaction.executeWithoutResult(status -> {
            for (String table : LEGACY_TABLES) {
                remap(table, mapping);
            }
            for (String[] child : CHILDREN) {
                jdbc.update("UPDATE " + child[0] + " c SET company_id = p.company_id FROM " + child[2]
                        + " p WHERE c." + child[1] + " = p.id AND p.company_id IS NOT NULL");
            }
            remapPendingEvents(mapping);
            mapping.putIfAbsent(legacyDefault, configured.getOrDefault(legacyDefault, identityDefault));
            mapping.forEach((legacy, target) -> {
                jdbc.update("INSERT INTO legacy_company_map (legacy_id, company_id) VALUES (?, ?)", legacy, target);
                jdbc.update("UPDATE legal_entities SET company_id = ? WHERE id = ? AND company_id IS NULL",
                        target, legacy);
            });
            jdbc.update("UPDATE legal_entities c SET company_id = p.company_id FROM legal_entities p "
                    + "WHERE c.parent_id = p.id AND c.company_id IS NULL AND p.company_id IS NOT NULL");
        });
        LOG.info("Compañías heredadas trasladadas a identidad: {}", mapping);
    }

    private Map<Long, Long> resolve(Set<Long> legacyIds, Long identityDefault) {
        Map<String, Long> byName = new HashMap<>();
        for (UserAccess.Membership company : defaultCompany.knownCompanies()) {
            if (company.legalName() != null) {
                byName.put(normalize(company.legalName()), company.companyId());
            }
        }
        Map<Long, String> legalNames = new HashMap<>();
        jdbc.query("SELECT id, legal_name FROM legal_entities",
                rs -> {
                    legalNames.put(rs.getLong(1), normalize(rs.getString(2)));
                });
        Map<Long, Long> mapping = new TreeMap<>();
        for (Long legacy : legacyIds) {
            Long target = configured.get(legacy);
            if (target == null) {
                target = byName.get(legalNames.get(legacy));
            }
            if (target == null && legacy.equals(legacyDefault)) {
                target = identityDefault;
            }
            if (target == null) {
                LOG.warn("La compañía heredada {} no tiene correspondencia en identidad; "
                        + "configúrala en valeerp.company.legacy-map", legacy);
                target = legacy;
            }
            mapping.put(legacy, target);
        }
        Set<Long> targets = new TreeSet<>(mapping.values());
        if (targets.size() != mapping.size()) {
            throw new IllegalStateException("Dos compañías heredadas apuntan a la misma compañía de identidad: "
                    + mapping);
        }
        return mapping;
    }

    private void remap(String table, Map<Long, Long> mapping) {
        Map<Long, Long> moved = mapping.entrySet().stream()
                .filter(entry -> !entry.getKey().equals(entry.getValue()))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        if (moved.isEmpty()) {
            return;
        }
        String ids = moved.keySet().stream().map(String::valueOf).collect(Collectors.joining(", "));
        jdbc.update("UPDATE " + table + " SET company_id = -company_id WHERE company_id IN (" + ids + ")");
        String cases = moved.entrySet().stream()
                .map(entry -> "WHEN -" + entry.getKey() + " THEN " + entry.getValue())
                .collect(Collectors.joining(" "));
        jdbc.update("UPDATE " + table + " SET company_id = CASE company_id " + cases
                + " ELSE company_id END WHERE company_id < 0");
    }

    private void remapPendingEvents(Map<Long, Long> mapping) {
        if (mapping.isEmpty()) {
            return;
        }
        String cases = mapping.entrySet().stream()
                .map(entry -> "WHEN '" + entry.getKey() + "' THEN " + entry.getValue())
                .collect(Collectors.joining(" "));
        jdbc.update("UPDATE outbox_messages SET company_id = CASE payload::jsonb ->> 'companyId' " + cases
                + " ELSE company_id END WHERE status <> 'DELIVERED' AND payload LIKE '{%'");
        jdbc.update("UPDATE outbox_messages SET payload = jsonb_set(payload::jsonb, '{companyId}', "
                + "to_jsonb(company_id))::text WHERE status <> 'DELIVERED' AND company_id IS NOT NULL "
                + "AND payload LIKE '{%'");
    }

    private static Map<Long, Long> parse(String raw) {
        Map<Long, Long> map = new HashMap<>();
        if (raw == null || raw.isBlank()) {
            return map;
        }
        for (String pair : raw.split(",")) {
            String[] parts = pair.split(":");
            if (parts.length != 2) {
                throw new IllegalStateException("valeerp.company.legacy-map espera pares origen:destino");
            }
            map.put(Long.valueOf(parts[0].trim()), CompanyContext.require(Long.valueOf(parts[1].trim())));
        }
        return map;
    }

    private static String normalize(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }
}
