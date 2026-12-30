package com.valeerp.accounting.posting;

import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.accounting.Journal;
import com.valeerp.accounting.JournalEntry;
import com.valeerp.accounting.JournalEntryDraftRequest;
import com.valeerp.accounting.JournalEntryLineDraft;
import com.valeerp.accounting.JournalEntryRepository;
import com.valeerp.accounting.JournalEntryService;
import com.valeerp.accounting.JournalEntryStatus;
import com.valeerp.accounting.JournalKind;
import com.valeerp.accounting.JournalService;
import com.valeerp.accounting.LedgerAccount;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.TimeProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Genera asientos automáticos una sola vez por documento de origen. */
@Service
public class AutoPostingService {

    private final PostingConfigService config;
    private final JournalService journalService;
    private final JournalEntryService entryService;
    private final JournalEntryRepository entryRepository;
    private final TimeProvider timeProvider;

    public AutoPostingService(PostingConfigService config, JournalService journalService,
                              JournalEntryService entryService, JournalEntryRepository entryRepository,
                              TimeProvider timeProvider) {
        this.config = config;
        this.journalService = journalService;
        this.entryService = entryService;
        this.entryRepository = entryRepository;
        this.timeProvider = timeProvider;
    }

    @Transactional
    public void post(PostingKind kind, String source, Long companyId, LocalDate date, String concept,
                     List<Line> lines) {
        Long company = config.companyOrDefault(companyId);
        String reference = kind.reference(source);
        if (find(company, reference).isPresent() || !config.enabled(company, kind)) {
            return;
        }
        Map<PostingRole, LedgerAccount> accounts = config.accounts(company);
        List<JournalEntryLineDraft> drafts = new ArrayList<>();
        String currency = null;
        boolean cash = false;
        for (Line line : lines) {
            if (line.amount() == null || !line.amount().isPositive()) {
                continue;
            }
            currency = line.amount().currency();
            cash |= line.role() == PostingRole.CASH;
            LedgerAccount account = line.account() == null ? accounts.get(line.role()) : line.account();
            drafts.add(line.debit()
                    ? JournalEntryLineDraft.debit(account, line.amount().amount(), null, null)
                    : JournalEntryLineDraft.credit(account, line.amount().amount(), null, null));
        }
        if (drafts.isEmpty()) {
            return;
        }
        JournalKind journalKind = cash ? JournalKind.CASH : kind.journalKind();
        Journal journal = journalService.ensureJournal(company, journalKind);
        String text = concept.length() > AccountingPolicy.CONCEPT_MAX_LENGTH
                ? concept.substring(0, AccountingPolicy.CONCEPT_MAX_LENGTH) : concept;
        entryService.postFromSource(key(company, reference), new JournalEntryDraftRequest(
                company, journal.getId(), date == null ? today() : date, text, reference, currency, drafts));
    }

    @Transactional
    public void reverse(PostingKind kind, String source, Long companyId) {
        Long company = config.companyOrDefault(companyId);
        find(company, kind.reference(source)).ifPresent(entry -> {
            if (entry.getStatus() == JournalEntryStatus.POSTED && entry.getReversesEntryId() == null) {
                LocalDate today = today();
                entryService.voidPosted(entry.getId(),
                        today.isBefore(entry.getEntryDate()) ? entry.getEntryDate() : today);
            }
        });
    }

    private Optional<JournalEntry> find(Long companyId, String reference) {
        Optional<JournalEntry> bySource = entryRepository.findBySourceKey(key(companyId, reference));
        if (bySource.isPresent()) {
            return bySource;
        }
        return entryRepository.findByCompanyIdAndReferenceDocument(companyId, reference).stream()
                .filter(entry -> entry.getReversesEntryId() == null)
                .findFirst();
    }

    private static String key(Long companyId, String reference) {
        return companyId + ":" + reference;
    }

    private LocalDate today() {
        return AccountingPolicy.today(timeProvider.now());
    }

    public record Line(PostingRole role, Money amount, boolean debit, LedgerAccount account) {
        public Line(PostingRole role, Money amount, boolean debit) {
            this(role, amount, debit, null);
        }

        public static Line debit(PostingRole role, Money amount) {
            return new Line(role, amount, true);
        }

        public static Line credit(PostingRole role, Money amount) {
            return new Line(role, amount, false);
        }
    }
}
