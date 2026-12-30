package com.valeerp.accounting.recurring;

public enum RecurrenceFrequency {
    MONTHLY(1),
    QUARTERLY(3),
    YEARLY(12);

    private final int months;

    RecurrenceFrequency(int months) {
        this.months = months;
    }

    public int months() {
        return months;
    }
}
