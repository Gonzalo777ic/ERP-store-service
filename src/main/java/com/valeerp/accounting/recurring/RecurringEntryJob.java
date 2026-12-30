package com.valeerp.accounting.recurring;

import com.valeerp.kernel.company.CompanyIteration;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Genera los asientos recurrentes vencidos de cada compañía. */
@Component
public class RecurringEntryJob {

    private static final String TABLE = "accounting_recurring_entries";

    private final RecurringEntryService service;
    private final CompanyIteration companies;

    public RecurringEntryJob(RecurringEntryService service, CompanyIteration companies) {
        this.service = service;
        this.companies = companies;
    }

    @Scheduled(fixedDelayString = "${valeerp.accounting.recurring-interval}",
            initialDelayString = "${valeerp.accounting.recurring-interval}")
    public void run() {
        companies.forEachCompanyIn(TABLE, service::scheduledRun);
    }
}
