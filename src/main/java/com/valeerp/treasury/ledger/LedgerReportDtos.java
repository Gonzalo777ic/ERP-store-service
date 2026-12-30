package com.valeerp.treasury.ledger;

import com.valeerp.treasury.MoneyDto;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class LedgerReportDtos {

    private LedgerReportDtos() {
    }

    public record Option(String code, String label) {
    }

    public record Settings(String baseCurrency, List<Option> sides, List<Option> buckets) {
    }

    public record Counterparties(boolean available, List<CounterpartyDirectory.Counterparty> items) {
    }

    public record StatementLine(LocalDate date, String kind, String kindLabel, String document, String description,
                                MoneyDto charge, MoneyDto credit, MoneyDto balance) {
    }

    public record StatementAccount(String currency, MoneyDto openingBalance, MoneyDto totalCharges,
                                   MoneyDto totalCredits, MoneyDto closingBalance, List<StatementLine> lines) {
    }

    public record Statement(Long companyId, String side, CounterpartyDirectory.Counterparty counterparty,
                            LocalDate from, LocalDate to, List<StatementAccount> accounts) {
    }

    public record AgingRow(Long counterpartyId, String counterpartyName, Map<String, MoneyDto> buckets,
                           MoneyDto total, MoneyDto overdue, MoneyDto advances) {
    }

    public record AgingDocument(Long documentId, String document, Long counterpartyId, String counterpartyName,
                                Integer installment, LocalDate dueDate, long daysOverdue, String bucket,
                                MoneyDto original, MoneyDto amount) {
    }

    public record Aging(Long companyId, String side, LocalDate asOf, String currency, boolean available,
                        List<Option> buckets, AgingRow totals, List<AgingRow> rows, List<AgingDocument> documents,
                        List<String> missingRates) {
    }
}
