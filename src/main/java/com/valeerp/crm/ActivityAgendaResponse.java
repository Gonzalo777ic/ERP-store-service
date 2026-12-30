package com.valeerp.crm;

import java.time.LocalDate;
import java.util.List;

public record ActivityAgendaResponse(
        LocalDate date,
        List<Item> reminders,
        List<Item> overdue,
        List<Item> today,
        List<Item> upcoming,
        List<Item> unscheduled
) {

    public record Item(ActivityResponse activity, String opportunityName, Long partnerId) {
    }
}
