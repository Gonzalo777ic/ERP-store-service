package com.valeerp.accounting;

import com.valeerp.kernel.DomainException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Registro manual de asientos resolviendo las cuentas desde el catálogo. */
@Service
public class ManualEntryService {

    private final JournalEntryService entryService;
    private final JournalService journalService;
    private final LedgerAccountCatalog catalog;

    public ManualEntryService(JournalEntryService entryService, JournalService journalService,
                              LedgerAccountCatalog catalog) {
        this.entryService = entryService;
        this.journalService = journalService;
        this.catalog = catalog;
    }

    @Transactional
    public JournalEntryResponse create(Request request) {
        Long companyId = AccountingPolicy.requireCompany(request.companyId());
        Long journalId = request.journalId() == null
                ? journalService.ensureMiscJournal(companyId).getId() : request.journalId();
        String concept = AccountingPolicy.requireText(request.concept(), AccountingPolicy.CONCEPT_MAX_LENGTH,
                "El concepto");
        String reference = request.referenceDocument();
        if (reference != null && reference.trim().length() > AccountingPolicy.REFERENCE_MAX_LENGTH) {
            throw new DomainException("La referencia excede " + AccountingPolicy.REFERENCE_MAX_LENGTH + " caracteres");
        }
        Map<String, LedgerAccount.Ref> accounts = catalog.index(companyId);
        List<JournalEntryLineDraft> lines = new ArrayList<>();
        for (Line line : request.lines() == null ? List.<Line>of() : request.lines()) {
            LedgerAccount.Ref ref = line.accountCode() == null ? null : accounts.get(line.accountCode().trim());
            if (ref == null) {
                throw new DomainException("Cuenta contable no encontrada: " + line.accountCode());
            }
            lines.add(new JournalEntryLineDraft(ref.code(), ref.name(), ref.accountClass().name(),
                    line.debit(), line.credit(), null, line.costCenterId()));
        }
        JournalEntryDraftRequest draft = new JournalEntryDraftRequest(companyId, journalId, request.entryDate(),
                concept, request.referenceDocument(), AccountingPolicy.currency(), lines);
        JournalEntry entry = request.post() ? entryService.proposeAndPost(draft) : entryService.createDraft(draft);
        return JournalEntryResponse.from(entry);
    }

    public record Line(String accountCode, BigDecimal debit, BigDecimal credit, Long costCenterId) {
    }

    public record Request(Long companyId, Long journalId, LocalDate entryDate, String concept,
                          String referenceDocument, boolean post, List<Line> lines) {
    }
}
