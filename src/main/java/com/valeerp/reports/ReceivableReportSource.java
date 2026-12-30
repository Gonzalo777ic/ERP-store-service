package com.valeerp.reports;

import com.valeerp.kernel.Money;

import java.time.LocalDate;
import java.util.List;

public interface ReceivableReportSource {

    record OpenReceivable(
            Long id,
            String documentNumber,
            String partnerName,
            LocalDate dueDate,
            Money paid,
            Money balance
    ) {
    }

    List<OpenReceivable> openReceivables();
}
