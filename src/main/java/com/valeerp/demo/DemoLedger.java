package com.valeerp.demo;

import com.valeerp.accounting.JournalEntryRepository;
import com.valeerp.accounting.posting.PostingKind;
import com.valeerp.demo.DemoSales.Issued;
import com.valeerp.treasury.SettlementEvent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/** Comprueba que los asientos del escenario ya están en el libro. */
@Component
@ConditionalOnProperty(name = CommercialDemoSeeder.ENABLED, havingValue = "true")
class DemoLedger {

    private final JournalEntryRepository entries;

    DemoLedger(JournalEntryRepository entries) {
        this.entries = entries;
    }

    @Transactional(readOnly = true)
    public List<String> missing(Long companyId, List<Issued> sales) {
        List<String> missing = new ArrayList<>();
        if (!entries.existsByCompanyIdAndConcept(companyId, DemoScenarioData.PURCHASE_CONCEPT)) {
            missing.add(DemoScenarioData.PURCHASE_CONCEPT);
        }
        for (Issued sale : sales) {
            String id = String.valueOf(sale.saleId());
            expect(companyId, PostingKind.SALE, id, missing);
            expect(companyId, PostingKind.COGS, id, missing);
            if (sale.collectionId() != null) {
                expect(companyId, PostingKind.COLLECTION,
                        SettlementEvent.Source.COLLECTION.key(sale.collectionId()), missing);
            }
        }
        return missing;
    }

    private void expect(Long companyId, PostingKind kind, String source, List<String> missing) {
        String reference = kind.reference(source);
        if (entries.findByCompanyIdAndReferenceDocument(companyId, reference).isEmpty()) {
            missing.add(reference);
        }
    }
}
