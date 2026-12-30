package com.valeerp.accounting;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.TimeProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Copia al libro único los asientos del antiguo libro de ventas. Es idempotente
 * y deja intactas las tablas de origen.
 */
@Component
public class LegacyLedgerMigration {

    private static final Logger log = LoggerFactory.getLogger(LegacyLedgerMigration.class);
    private static final String LEGACY_ENTRIES = "accounting_journal_entries";
    private static final String LEGACY_LINES = "accounting_journal_lines";
    private static final int CONCEPT_MAX_LENGTH = 240;
    private static final int ACCOUNT_NAME_MAX_LENGTH = 160;
    private static final int MEMO_MAX_LENGTH = 240;

    private final JdbcTemplate jdbc;
    private final JournalEntryRepository entryRepository;
    private final JournalService journalService;
    private final ChartAccountRepository chartAccountRepository;
    private final LedgerProperties ledger;
    private final TimeProvider timeProvider;
    private final TransactionTemplate transaction;

    public LegacyLedgerMigration(JdbcTemplate jdbc,
                                 JournalEntryRepository entryRepository,
                                 JournalService journalService,
                                 ChartAccountRepository chartAccountRepository,
                                 LedgerProperties ledger,
                                 TimeProvider timeProvider,
                                 PlatformTransactionManager transactionManager) {
        this.jdbc = jdbc;
        this.entryRepository = entryRepository;
        this.journalService = journalService;
        this.chartAccountRepository = chartAccountRepository;
        this.ledger = ledger;
        this.timeProvider = timeProvider;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void migrate() {
        if (!exists(LEGACY_ENTRIES) || !exists(LEGACY_LINES)) {
            return;
        }
        Set<Long> imported = new HashSet<>(entryRepository.findImportedLegacyIds());
        List<LegacyEntry> pending = jdbc.query("""
                SELECT id, entry_date, concept, reference_doc FROM accounting_journal_entries ORDER BY id
                """, (rs, row) -> new LegacyEntry(rs.getLong("id"),
                rs.getObject("entry_date", LocalDateTime.class),
                rs.getString("concept"), rs.getString("reference_doc")))
                .stream().filter(entry -> !imported.contains(entry.id())).toList();
        if (pending.isEmpty()) {
            return;
        }
        Map<Long, List<LegacyLine>> lines = loadLines();
        Long companyId = com.valeerp.kernel.company.CompanyContext.defaultCompany();
        Long journalId = transaction.execute(status -> journalService.ensureSalesJournal(companyId).getId());
        int count = 0;
        for (LegacyEntry legacy : pending) {
            try {
                transaction.executeWithoutResult(status ->
                        importEntry(companyId, journalId, legacy, lines.getOrDefault(legacy.id(), List.of())));
                count++;
            } catch (DomainException ex) {
                log.warn("Asiento heredado {} no migrado: {}", legacy.id(), ex.getMessage());
            }
        }
        log.info("Asientos heredados migrados al libro único: {}", count);
    }

    private void importEntry(Long companyId, Long journalId, LegacyEntry legacy, List<LegacyLine> lines) {
        String currency = AccountingPolicy.DEFAULT_CURRENCY.code();
        String concept = legacy.concept() == null || legacy.concept().isBlank()
                ? AccountingPolicy.SALES_JOURNAL_NAME : legacy.concept();
        JournalEntry entry = JournalEntry.draft(companyId, journalId, legacy.date().toLocalDate(),
                truncate(concept, CONCEPT_MAX_LENGTH), legacy.reference(), currency);
        entry.markImported(legacy.id());
        for (LegacyLine line : lines) {
            Money debit = money(line.debit(), currency);
            Money credit = money(line.credit(), currency);
            if (debit.isZero() && credit.isZero()) {
                continue;
            }
            String name = line.name() == null || line.name().isBlank() ? line.code() : line.name();
            entry.addLine(line.code(), truncate(name, ACCOUNT_NAME_MAX_LENGTH),
                    classify(companyId, line.code()), debit, credit,
                    line.costCenter() == null ? null : truncate(line.costCenter(), MEMO_MAX_LENGTH));
        }
        Instant postedAt = legacy.date().atZone(ZoneId.systemDefault()).toInstant();
        entry.post(null, postedAt);
        JournalEntry saved = entryRepository.save(entry);
        linkReversal(companyId, saved);
    }

    private void linkReversal(Long companyId, JournalEntry reversal) {
        String reference = reversal.getReferenceDocument();
        String prefix = AccountingPolicy.REVERSAL_REFERENCE_PREFIX;
        if (reference == null || !reference.startsWith(prefix)) {
            return;
        }
        for (JournalEntry original : entryRepository.findByCompanyIdAndReferenceDocument(
                companyId, reference.substring(prefix.length()))) {
            if (original.getStatus() == JournalEntryStatus.POSTED && original.getReversesEntryId() == null) {
                reversal.markHistoricalReversal(original, timeProvider.now());
                entryRepository.save(original);
                entryRepository.save(reversal);
                return;
            }
        }
    }

    private AccountClass classify(Long companyId, String code) {
        if (code.equals(ledger.receivableCode())) {
            return AccountClass.ASSET;
        }
        if (code.equals(ledger.taxCode()) || code.equals(ledger.payableCode())) {
            return AccountClass.LIABILITY;
        }
        if (code.equals(ledger.revenueCode())) {
            return AccountClass.INCOME;
        }
        if (code.equals(ledger.expenseCode())) {
            return AccountClass.EXPENSE;
        }
        return chartAccountRepository.findByCompanyIdAndCode(companyId, code)
                .map(ChartAccount::getAccountClass)
                .orElseGet(() -> AccountingPolicy.classOfPcgeCode(code));
    }

    private Map<Long, List<LegacyLine>> loadLines() {
        Map<Long, List<LegacyLine>> byEntry = new HashMap<>();
        jdbc.query("""
                SELECT journal_entry_id, account_code, account_name, debit, credit, cost_center
                FROM accounting_journal_lines ORDER BY id
                """, rs -> {
            byEntry.computeIfAbsent(rs.getLong("journal_entry_id"), key -> new ArrayList<>())
                    .add(new LegacyLine(rs.getString("account_code"), rs.getString("account_name"),
                            rs.getBigDecimal("debit"), rs.getBigDecimal("credit"), rs.getString("cost_center")));
        });
        return byEntry;
    }

    private boolean exists(String table) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.tables
                WHERE table_schema = current_schema() AND table_name = ?
                """, Integer.class, table);
        return count != null && count > 0;
    }

    private static Money money(BigDecimal value, String currency) {
        return Money.of(value == null ? BigDecimal.ZERO : value, currency);
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    private record LegacyEntry(Long id, LocalDateTime date, String concept, String reference) {
    }

    private record LegacyLine(String code, String name, BigDecimal debit, BigDecimal credit, String costCenter) {
    }
}
