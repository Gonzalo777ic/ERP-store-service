package com.valeerp.accounting.overview;

import com.valeerp.accounting.Journal;
import com.valeerp.accounting.JournalEntry;
import com.valeerp.accounting.JournalEntryRepository;
import com.valeerp.accounting.JournalEntryStatus;
import com.valeerp.accounting.JournalRepository;
import com.valeerp.accounting.overview.AccountingOverviewDtos.EntryLineView;
import com.valeerp.accounting.overview.AccountingOverviewDtos.EntryView;
import com.valeerp.accounting.overview.AccountingOverviewDtos.JournalView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/** Lectura de los diarios y asientos de una compañía. */
@Service
@Transactional(readOnly = true)
public class LedgerOverviewService {

    private final JournalRepository journalRepository;
    private final JournalEntryRepository entryRepository;

    public LedgerOverviewService(JournalRepository journalRepository, JournalEntryRepository entryRepository) {
        this.journalRepository = journalRepository;
        this.entryRepository = entryRepository;
    }

    public List<JournalView> journals(Long companyId) {
        return journalRepository.findByCompanyIdOrderByCodeAsc(companyId).stream()
                .filter(journal -> !journal.isRetired())
                .map(LedgerOverviewService::toView)
                .toList();
    }

    public List<EntryView> entries(Long companyId, Long journalId, JournalEntryStatus status, String search) {
        String term = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        return entryRepository.findByCompanyIdOrderByEntryDateDescIdDesc(companyId).stream()
                .filter(entry -> journalId == null || journalId.equals(entry.getJournalId()))
                .filter(entry -> status == null || status == entry.getStatus())
                .map(LedgerOverviewService::toView)
                .filter(entry -> term.isEmpty() || matches(entry, term))
                .toList();
    }

    private static EntryView toView(JournalEntry entry) {
        List<EntryLineView> lines = entry.getLines().stream()
                .map(line -> new EntryLineView(line.getId(), line.getAccountCode(), line.getAccountName(),
                        line.debit().amount(), line.credit().amount(), line.getMemo(), line.getCostCenterId()))
                .toList();
        return new EntryView(
                String.valueOf(entry.getId()),
                entry.getId(),
                AccountingOverviewPolicy.ENTRY_PREFIX + entry.getId(),
                entry.getJournalId(),
                entry.getEntryDate(),
                entry.getConcept(),
                entry.getReferenceDocument(),
                entry.getStatus(),
                entry.getReversesEntryId(),
                entry.getCurrencyCode(),
                entry.totalDebit().amount(),
                entry.totalCredit().amount(),
                entry.isBalanced(),
                lines
        );
    }

    private static JournalView toView(Journal journal) {
        return new JournalView(journal.getId(), journal.getCompanyId(), journal.getCode(), journal.getName(),
                journal.getKind(), journal.getDefaultAccountId());
    }

    private static boolean matches(EntryView entry, String term) {
        String haystack = String.join(" ", entry.number(), entry.concept(),
                entry.referenceDocument() == null ? "" : entry.referenceDocument());
        return haystack.toLowerCase(Locale.ROOT).contains(term);
    }
}
