package com.valeerp.accounting.recurring;

import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.accounting.Journal;
import com.valeerp.accounting.JournalEntry;
import com.valeerp.accounting.JournalEntryService;
import com.valeerp.accounting.JournalService;
import com.valeerp.accounting.LedgerAccount;
import com.valeerp.accounting.LedgerAccountCatalog;
import com.valeerp.accounting.costcenter.CostCenterService;
import com.valeerp.accounting.recurring.RecurringDtos.LineRequest;
import com.valeerp.accounting.recurring.RecurringDtos.RecurringRequest;
import com.valeerp.accounting.recurring.RecurringDtos.RecurringView;
import com.valeerp.accounting.recurring.RecurringDtos.RunResult;
import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.TimeProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@Service
public class RecurringEntryService {

    private static final Logger log = LoggerFactory.getLogger(RecurringEntryService.class);

    private final RecurringEntryRepository repository;
    private final JournalService journalService;
    private final JournalEntryService entryService;
    private final LedgerAccountCatalog catalog;
    private final CostCenterService costCenterService;
    private final TimeProvider timeProvider;
    private final TransactionTemplate transaction;

    public RecurringEntryService(RecurringEntryRepository repository,
                                 JournalService journalService,
                                 JournalEntryService entryService,
                                 LedgerAccountCatalog catalog,
                                 CostCenterService costCenterService,
                                 TimeProvider timeProvider,
                                 PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.journalService = journalService;
        this.entryService = entryService;
        this.catalog = catalog;
        this.costCenterService = costCenterService;
        this.timeProvider = timeProvider;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    @Transactional(readOnly = true)
    public List<RecurringView> list(Long companyId) {
        return repository.findByCompanyIdOrderByIdDesc(AccountingPolicy.requireCompany(companyId)).stream()
                .map(RecurringView::from).toList();
    }

    @Transactional
    public RecurringView create(RecurringRequest request) {
        Long companyId = AccountingPolicy.requireCompany(request.companyId());
        Journal journal = request.journalId() == null
                ? journalService.ensureMiscJournal(companyId) : journalService.require(request.journalId());
        if (!journal.getCompanyId().equals(companyId) || journal.isRetired()) {
            throw new DomainException("El diario no está disponible para la compañía");
        }
        Map<String, LedgerAccount.Ref> accounts = catalog.index(companyId);
        List<RecurringLine> lines = new ArrayList<>();
        for (LineRequest line : request.lines() == null ? List.<LineRequest>of() : request.lines()) {
            LedgerAccount.Ref ref = line.accountCode() == null ? null : accounts.get(line.accountCode().trim());
            if (ref == null) {
                throw new DomainException("Cuenta contable no encontrada: " + line.accountCode());
            }
            lines.add(RecurringLine.of(LedgerAccount.of(ref.code(), ref.name(), ref.accountClass()),
                    AccountingPolicy.money(line.debit()), AccountingPolicy.money(line.credit()),
                    costCenterService.optional(companyId, line.costCenterId())));
        }
        RecurringEntry entry = RecurringEntry.schedule(companyId, journal.getId(), request.concept(),
                request.frequency(), request.startDate(), request.endDate(), lines);
        return RecurringView.from(repository.save(entry));
    }

    @Transactional
    public RecurringView pause(Long id) {
        return change(id, RecurringEntry::pause);
    }

    @Transactional
    public RecurringView resume(Long id) {
        return change(id, RecurringEntry::resume);
    }

    @Transactional
    public void retire(Long id) {
        change(id, entry -> entry.retire(Actors.currentActor(), timeProvider.now()));
    }

    public RunResult runDue(Long companyId) {
        LocalDate today = AccountingPolicy.today(timeProvider.now());
        return run(repository.findByCompanyIdAndStatusAndNextRunDateLessThanEqual(
                AccountingPolicy.requireCompany(companyId), RecurringStatus.ACTIVE, today), today);
    }

    public void scheduledRun() {
        LocalDate today = AccountingPolicy.today(timeProvider.now());
        RunResult result = run(repository.findByStatusAndNextRunDateLessThanEqual(RecurringStatus.ACTIVE, today),
                today);
        if (result.generated() > 0 || result.failed() > 0) {
            log.info("Asientos recurrentes generados: {}, fallidos: {}", result.generated(), result.failed());
        }
    }

    private RunResult run(List<RecurringEntry> due, LocalDate today) {
        int generated = 0;
        int failed = 0;
        for (RecurringEntry template : due) {
            Long id = template.getId();
            try {
                while (Boolean.TRUE.equals(transaction.execute(status -> generateNext(id, today)))) {
                    generated++;
                }
            } catch (RuntimeException ex) {
                failed++;
                transaction.executeWithoutResult(status -> repository.findById(id).ifPresent(entry -> {
                    entry.markFailed(ex instanceof DomainException ? ex.getMessage() : null);
                    repository.save(entry);
                }));
                log.warn("No se pudo generar el asiento recurrente {}", id, ex);
            }
        }
        return new RunResult(generated, failed);
    }

    private boolean generateNext(Long id, LocalDate today) {
        RecurringEntry entry = require(id);
        if (!entry.isDue(today)) {
            return false;
        }
        JournalEntry posted = entryService.proposeAndPost(entry.nextDraft());
        entry.markGenerated(posted.getId());
        repository.save(entry);
        return true;
    }

    private RecurringView change(Long id, Consumer<RecurringEntry> action) {
        RecurringEntry entry = require(id);
        action.accept(entry);
        return RecurringView.from(repository.save(entry));
    }

    private RecurringEntry require(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE,
                        "Asiento recurrente no encontrado"));
    }
}
