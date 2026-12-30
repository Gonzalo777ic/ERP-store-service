package com.valeerp.treasury;

import com.valeerp.kernel.DomainEntity;
import jakarta.persistence.EntityListeners;
import com.valeerp.kernel.company.CompanyGuard;
import com.valeerp.kernel.company.CompanyOwned;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.Currency;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.Money;
import com.valeerp.store.service.model.CashMovement;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Extracto bancario importado para conciliación manual. Se conserva y se cancela por estado. */
@Entity
@EntityListeners(CompanyGuard.class)
@Filter(name = CompanyContext.FILTER)
@Table(name = "bank_statements", indexes = {
        @Index(name = "bank_statements_company_idx", columnList = "company_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BankStatement extends DomainEntity implements CompanyOwned {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "bank_account_id", nullable = false)
    private Long bankAccountId;

    @Column(name = "file_name", nullable = false, length = TreasuryPolicy.NAME_MAX_LENGTH)
    private String fileName;

    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private BankStatementStatus status;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDate periodEnd;

    @Column(name = "line_count", nullable = false)
    private int lineCount;

    @Column(name = "matched_count", nullable = false)
    private int matchedCount;

    @Column(name = "imported_at", nullable = false)
    private Instant importedAt;

    @Column(name = "imported_by", length = 120)
    private String importedBy;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Getter(AccessLevel.NONE)
    @OneToMany(mappedBy = "statement", cascade = CascadeType.ALL)
    @OrderBy("lineNumber ASC")
    private List<BankStatementLine> lines = new ArrayList<>();

    public static BankStatement importRows(Long companyId, Long bankAccountId, String fileName, String contentHash,
                                           String currency, List<BankStatementCsvParser.Row> rows,
                                           String actor, Instant when) {
        if (companyId == null || bankAccountId == null) {
            throw new DomainException("El extracto exige compañía y cuenta bancaria");
        }
        if (fileName == null || fileName.isBlank()) {
            throw new DomainException("El nombre del archivo es obligatorio");
        }
        if (rows == null || rows.isEmpty()) {
            throw new DomainException("El extracto no tiene líneas");
        }
        if (rows.size() > TreasuryPolicy.BANK_STATEMENT_MAX_LINES) {
            throw new DomainException("El extracto excede el máximo de " + TreasuryPolicy.BANK_STATEMENT_MAX_LINES + " líneas");
        }
        BankStatement statement = new BankStatement();
        statement.companyId = companyId;
        statement.bankAccountId = bankAccountId;
        String name = fileName.trim();
        statement.fileName = name.length() > TreasuryPolicy.NAME_MAX_LENGTH
                ? name.substring(0, TreasuryPolicy.NAME_MAX_LENGTH) : name;
        statement.contentHash = contentHash;
        statement.currencyCode = Currency.of(currency).code();
        statement.status = BankStatementStatus.OPEN;
        statement.importedAt = when;
        statement.importedBy = actor;
        int number = 1;
        for (BankStatementCsvParser.Row row : rows) {
            statement.lines.add(BankStatementLine.create(statement, number++, row, statement.currencyCode));
        }
        statement.lineCount = rows.size();
        statement.periodStart = rows.stream().map(BankStatementCsvParser.Row::date).min(LocalDate::compareTo).orElseThrow();
        statement.periodEnd = rows.stream().map(BankStatementCsvParser.Row::date).max(LocalDate::compareTo).orElseThrow();
        return statement;
    }

    public List<BankStatementLine> getLines() {
        return Collections.unmodifiableList(lines);
    }

    public BankStatementLine line(Long lineId) {
        return lines.stream()
                .filter(line -> line.getId().equals(lineId))
                .findFirst()
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Línea de extracto no encontrada"));
    }

    public void match(Long lineId, CashMovement movement, String actor, Instant when) {
        requireOpen();
        line(lineId).match(movement, bankAccountId, actor, when);
        matchedCount++;
    }

    public void unmatch(Long lineId) {
        requireOpen();
        line(lineId).unmatch();
        matchedCount--;
    }

    public void close(Instant when) {
        requireOpen();
        if (matchedCount < lineCount) {
            throw new DomainException("Concilia todas las líneas antes de cerrar el extracto");
        }
        this.status = BankStatementStatus.CLOSED;
        this.closedAt = when;
    }

    public void reopen() {
        if (status != BankStatementStatus.CLOSED) {
            throw new DomainException("Solo un extracto cerrado se puede reabrir");
        }
        this.status = BankStatementStatus.OPEN;
        this.closedAt = null;
    }

    public void cancel(Instant when) {
        requireOpen();
        lines.forEach(BankStatementLine::release);
        this.matchedCount = 0;
        this.status = BankStatementStatus.CANCELLED;
        this.closedAt = when;
    }

    public Money total() {
        return lines.stream().map(BankStatementLine::money).reduce(Money.zero(currencyCode), Money::plus);
    }

    public Money matchedTotal() {
        return lines.stream().filter(BankStatementLine::isMatched)
                .map(BankStatementLine::money).reduce(Money.zero(currencyCode), Money::plus);
    }

    private void requireOpen() {
        if (status != BankStatementStatus.OPEN) {
            throw new DomainException("El extracto no está abierto");
        }
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof BankStatement that && id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
