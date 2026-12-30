package com.valeerp.accounting;

import com.valeerp.accounting.IncomeStatementResponse.Comparison;
import com.valeerp.accounting.IncomeStatementResponse.Line;
import com.valeerp.accounting.IncomeStatementResponse.Range;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Estado de resultados de un periodo comparado con el anterior. */
@Service
@Transactional(readOnly = true)
public class IncomeStatementService {

    private static final String PREVIOUS_RANGE_CODE = "Anterior";

    private final AccountingPeriodRepository periodRepository;
    private final JournalEntryRepository entryRepository;

    public IncomeStatementService(AccountingPeriodRepository periodRepository,
                                  JournalEntryRepository entryRepository) {
        this.periodRepository = periodRepository;
        this.entryRepository = entryRepository;
    }

    public IncomeStatementResponse build(Long companyId, Long periodId) {
        AccountingPolicy.requireCompany(companyId);
        AccountingPeriod period = periodRepository.findById(periodId)
                .filter(found -> found.getCompanyId().equals(companyId))
                .orElseThrow(() -> new DomainException("Periodo no encontrado para la compañía"));
        Range current = range(period);
        Range previous = periodRepository
                .findFirstByCompanyIdAndEndDateBeforeOrderByEndDateDesc(companyId, period.getStartDate())
                .map(IncomeStatementService::range)
                .orElseGet(() -> precedingRange(period.getStartDate(), period.getEndDate()));

        Map<String, Row> rows = new TreeMap<>();
        collect(companyId, current, rows, true);
        collect(companyId, previous, rows, false);

        List<Line> income = new ArrayList<>();
        List<Line> expenses = new ArrayList<>();
        Money[] in = {AccountingPolicy.zero(), AccountingPolicy.zero()};
        Money[] out = {AccountingPolicy.zero(), AccountingPolicy.zero()};
        for (Row row : rows.values()) {
            if (row.current.isZero() && row.previous.isZero()) {
                continue;
            }
            boolean isIncome = row.type == AccountClass.INCOME;
            (isIncome ? income : expenses).add(new Line(row.code, row.name, compare(row.current, row.previous)));
            Money[] totals = isIncome ? in : out;
            totals[0] = totals[0].plus(row.current);
            totals[1] = totals[1].plus(row.previous);
        }
        return new IncomeStatementResponse(companyId, AccountingPolicy.currency(), current, previous,
                income, expenses, compare(in[0], in[1]), compare(out[0], out[1]),
                compare(in[0].minus(out[0]), in[1].minus(out[1])));
    }

    /** Rango inmediatamente anterior con la misma duración. */
    static Range precedingRange(LocalDate from, LocalDate to) {
        LocalDate end = from.minusDays(1);
        boolean wholeMonths = from.getDayOfMonth() == 1 && to.equals(YearMonth.from(to).atEndOfMonth());
        LocalDate start = wholeMonths
                ? from.minusMonths(ChronoUnit.MONTHS.between(YearMonth.from(from), YearMonth.from(to)) + 1)
                : end.minusDays(ChronoUnit.DAYS.between(from, to));
        return new Range(null, PREVIOUS_RANGE_CODE, start, end);
    }

    private void collect(Long companyId, Range range, Map<String, Row> rows, boolean current) {
        for (JournalEntry entry : entryRepository.findPostedBetween(companyId, range.fromDate(), range.toDate())) {
            for (JournalEntryLine line : entry.getLines()) {
                if (!AccountingPolicy.isResult(line.getAccountClass())) {
                    continue;
                }
                Row row = rows.computeIfAbsent(line.getAccountCode(),
                        code -> new Row(code, line.getAccountName(), line.getAccountClass()));
                Money amount = AccountingPolicy.naturalBalance(row.type, line.debit(), line.credit());
                if (current) {
                    row.current = row.current.plus(amount);
                } else {
                    row.previous = row.previous.plus(amount);
                }
            }
        }
    }

    private static Comparison compare(Money current, Money previous) {
        Money variance = current.minus(previous);
        return new Comparison(current.amount(), previous.amount(), variance.amount(),
                AccountingPolicy.percentOf(variance, previous));
    }

    private static Range range(AccountingPeriod period) {
        return new Range(period.getId(), period.getCode(), period.getStartDate(), period.getEndDate());
    }

    private static final class Row {
        private final String code;
        private final String name;
        private final AccountClass type;
        private Money current = AccountingPolicy.zero();
        private Money previous = AccountingPolicy.zero();

        private Row(String code, String name, AccountClass type) {
            this.code = code;
            this.name = name;
            this.type = type;
        }
    }
}
