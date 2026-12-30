package com.valeerp.accounting.recurring;

import jakarta.persistence.EntityListeners;
import com.valeerp.kernel.company.CompanyGuard;
import com.valeerp.kernel.company.CompanyOwned;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.accounting.JournalEntryDraftRequest;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.SoftDeletable;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Plantilla de asiento que se publica periódicamente. */
@Entity
@EntityListeners(CompanyGuard.class)
@Filter(name = CompanyContext.FILTER)
@Table(name = "accounting_recurring_entries")
@SQLRestriction("deleted_at IS NULL")
public class RecurringEntry extends SoftDeletable implements CompanyOwned {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private long version;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "journal_id", nullable = false)
    private Long journalId;

    @Column(nullable = false, length = AccountingPolicy.CONCEPT_MAX_LENGTH)
    private String concept;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RecurrenceFrequency frequency;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "next_run_date")
    private LocalDate nextRunDate;

    @Column(name = "generated_count", nullable = false)
    private int generatedCount;

    @Column(name = "last_entry_id")
    private Long lastEntryId;

    @Column(name = "last_error", length = AccountingPolicy.CONCEPT_MAX_LENGTH)
    private String lastError;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RecurringStatus status;

    @ElementCollection
    @CollectionTable(name = "accounting_recurring_lines", joinColumns = @JoinColumn(name = "recurring_id"))
    private List<RecurringLine> lines = new ArrayList<>();

    protected RecurringEntry() {
    }

    public static RecurringEntry schedule(Long companyId, Long journalId, String concept,
                                          RecurrenceFrequency frequency, LocalDate startDate, LocalDate endDate,
                                          List<RecurringLine> lines) {
        if (journalId == null) {
            throw new DomainException("El diario es obligatorio");
        }
        if (frequency == null) {
            throw new DomainException("La frecuencia es obligatoria");
        }
        AccountingPolicy.requireDate(startDate, "La fecha de inicio");
        if (endDate != null && endDate.isBefore(startDate)) {
            throw new DomainException("La fecha fin no puede ser anterior al inicio");
        }
        if (lines == null || lines.size() < 2) {
            throw new DomainException("El asiento recurrente requiere al menos dos líneas");
        }
        RecurringEntry entry = new RecurringEntry();
        entry.companyId = AccountingPolicy.requireCompany(companyId);
        entry.journalId = journalId;
        entry.concept = AccountingPolicy.requireText(concept, AccountingPolicy.CONCEPT_MAX_LENGTH, "El concepto");
        entry.frequency = frequency;
        entry.startDate = startDate;
        entry.endDate = endDate;
        entry.nextRunDate = startDate;
        entry.status = RecurringStatus.ACTIVE;
        entry.lines.addAll(lines);
        Money credit = AccountingPolicy.zero();
        for (RecurringLine line : lines) {
            credit = credit.plus(line.credit());
        }
        if (!entry.total().equals(credit)) {
            throw new DomainException("Asiento desbalanceado: debe " + entry.total() + " != haber " + credit);
        }
        return entry;
    }

    public boolean isDue(LocalDate today) {
        return status == RecurringStatus.ACTIVE && nextRunDate != null && !nextRunDate.isAfter(today);
    }

    public JournalEntryDraftRequest nextDraft() {
        if (status != RecurringStatus.ACTIVE || nextRunDate == null) {
            throw new DomainException("El asiento recurrente no está activo");
        }
        return new JournalEntryDraftRequest(companyId, journalId, nextRunDate, concept,
                AccountingPolicy.RECURRING_REFERENCE_PREFIX + id + "-" + nextRunDate,
                AccountingPolicy.currency(), lines.stream().map(RecurringLine::toDraft).toList());
    }

    public void markGenerated(Long entryId) {
        generatedCount++;
        lastEntryId = entryId;
        lastError = null;
        LocalDate next = startDate.plusMonths((long) frequency.months() * generatedCount);
        if (endDate != null && next.isAfter(endDate)) {
            nextRunDate = null;
            status = RecurringStatus.FINISHED;
        } else {
            nextRunDate = next;
        }
    }

    public void markFailed(String message) {
        String value = message == null ? "Error al generar el asiento" : message;
        lastError = value.length() > AccountingPolicy.CONCEPT_MAX_LENGTH
                ? value.substring(0, AccountingPolicy.CONCEPT_MAX_LENGTH) : value;
    }

    public void pause() {
        if (status != RecurringStatus.ACTIVE) {
            throw new DomainException("Solo se pausa un asiento recurrente activo");
        }
        status = RecurringStatus.PAUSED;
    }

    public void resume() {
        if (status != RecurringStatus.PAUSED) {
            throw new DomainException("Solo se reanuda un asiento recurrente pausado");
        }
        status = RecurringStatus.ACTIVE;
    }

    public Money total() {
        Money total = AccountingPolicy.zero();
        for (RecurringLine line : lines) {
            total = total.plus(line.debit());
        }
        return total;
    }

    public Long getId() {
        return id;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public Long getJournalId() {
        return journalId;
    }

    public String getConcept() {
        return concept;
    }

    public RecurrenceFrequency getFrequency() {
        return frequency;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public LocalDate getNextRunDate() {
        return nextRunDate;
    }

    public int getGeneratedCount() {
        return generatedCount;
    }

    public Long getLastEntryId() {
        return lastEntryId;
    }

    public String getLastError() {
        return lastError;
    }

    public RecurringStatus getStatus() {
        return status;
    }

    public List<RecurringLine> getLines() {
        return List.copyOf(lines);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof RecurringEntry entry && id != null && id.equals(entry.id));
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
