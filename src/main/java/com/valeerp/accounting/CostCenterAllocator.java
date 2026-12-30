package com.valeerp.accounting;

import java.util.List;

/** Reparte las líneas de resultado entre centros de costo antes de registrar el asiento. */
public interface CostCenterAllocator {

    List<JournalEntryLineDraft> allocate(Long companyId, String currency, List<JournalEntryLineDraft> lines);
}
