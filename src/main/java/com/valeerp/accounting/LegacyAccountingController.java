package com.valeerp.accounting;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Fachada de compatibilidad del antiguo /api/accounting/entries sobre el libro único. */
@RestController
@RequestMapping("/api/accounting/entries")
@PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_ACCOUNTANT')")
@Transactional(readOnly = true)
public class LegacyAccountingController {

    private final JournalEntryRepository entryRepository;
    private final JournalEntryService entryService;

    public LegacyAccountingController(JournalEntryRepository entryRepository, JournalEntryService entryService) {
        this.entryRepository = entryRepository;
        this.entryService = entryService;
    }

    @GetMapping
    public List<LegacyEntry> getAllEntries() {
        return entryRepository.findAllByOrderByEntryDateDescIdDesc().stream().map(LegacyEntry::from).toList();
    }

    @GetMapping("/{id}")
    public LegacyEntry getEntryById(@PathVariable Long id) {
        return LegacyEntry.from(entryService.require(id));
    }

    @GetMapping("/reference/{ref}")
    public List<LegacyEntry> getEntriesByReference(@PathVariable String ref) {
        return entryService.byReference(ref).stream().map(LegacyEntry::from).toList();
    }

    public record LegacyEntry(Long id, LocalDateTime entryDate, String concept, String referenceDocument,
                              JournalEntryStatus status, boolean balanced, List<LegacyLine> lines) {
        static LegacyEntry from(JournalEntry entry) {
            return new LegacyEntry(entry.getId(), entry.getEntryDate().atStartOfDay(), entry.getConcept(),
                    entry.getReferenceDocument(), entry.getStatus(), entry.isBalanced(),
                    entry.getLines().stream().map(LegacyLine::from).toList());
        }
    }

    public record LegacyLine(Long id, String accountCode, String accountName, BigDecimal debit,
                             BigDecimal credit, String costCenter) {
        static LegacyLine from(JournalEntryLine line) {
            return new LegacyLine(line.getId(), line.getAccountCode(), line.getAccountName(),
                    line.debit().amount(), line.credit().amount(), line.getMemo());
        }
    }
}
