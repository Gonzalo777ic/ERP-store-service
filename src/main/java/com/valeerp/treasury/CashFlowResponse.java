package com.valeerp.treasury;

import java.time.LocalDate;
import java.util.List;

public record CashFlowResponse(
        Long companyId,
        LocalDate from,
        LocalDate to,
        String grouping,
        String currency,
        boolean receivablesIncluded,
        MoneyDto openingBalance,
        MoneyDto totalInflow,
        MoneyDto totalOutflow,
        MoneyDto netFlow,
        MoneyDto closingBalance,
        List<String> missingRates,
        List<Period> periods,
        List<Item> items
) {

    public record Period(LocalDate start, LocalDate end, boolean overdue, MoneyDto inflow, MoneyDto outflow,
                         MoneyDto net, MoneyDto cumulative) {
    }

    public record Item(String kind, Long documentId, String document, String partnerName, Integer installment,
                       LocalDate dueDate, boolean overdue, MoneyDto original, MoneyDto amount) {
    }

    public record Settings(int defaultDays, int maxDays, String currency, List<Option> groupings) {
    }

    public record Option(String code, String label) {
    }
}
