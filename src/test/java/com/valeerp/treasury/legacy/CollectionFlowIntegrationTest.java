package com.valeerp.treasury.legacy;

import com.valeerp.accounting.JournalEntry;
import com.valeerp.accounting.JournalEntryStatus;
import com.valeerp.accounting.posting.PostingKind;
import com.valeerp.accounting.posting.PostingRole;
import com.valeerp.kernel.DomainException;
import com.valeerp.store.service.model.AccountsReceivable;
import com.valeerp.store.service.model.AccountsReceivableStatus;
import com.valeerp.store.service.model.CashMovement;
import com.valeerp.store.service.model.CashMovementStatus;
import com.valeerp.store.service.model.CashMovementType;
import com.valeerp.store.service.model.Collection;
import com.valeerp.store.service.model.CollectionStatus;
import com.valeerp.store.service.model.InstallmentStatus;
import com.valeerp.store.service.repository.AccountsReceivableRepository;
import com.valeerp.store.service.repository.CashMovementRepository;
import com.valeerp.store.service.repository.CollectionRepository;
import com.valeerp.support.SalesFlowSupport;
import com.valeerp.treasury.PaymentMethodCreateRequest;
import com.valeerp.treasury.PaymentMethodKind;
import com.valeerp.treasury.PaymentMethodService;
import com.valeerp.treasury.SettlementEvent;
import com.valeerp.treasury.TreasuryPolicy;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CollectionFlowIntegrationTest extends SalesFlowSupport {

    @Autowired
    private CollectionService collectionService;
    @Autowired
    private CollectionRepository collections;
    @Autowired
    private AccountsReceivableRepository receivables;
    @Autowired
    private CashMovementRepository cashMovements;
    @Autowired
    private PaymentMethodService paymentMethods;

    @Test
    void collectionSettlesReceivablePostsJournalEntryAndCancellationReversesIt() {
        Long saleId = saleOrders.confirm(quotation(customer()).getId()).getSaleId();
        Long methodId = paymentMethods.create(new PaymentMethodCreateRequest("T" + unique(), "Efectivo de prueba",
                PaymentMethodKind.CASH.name(), false)).getId();

        Collection collection = collectionService.register(saleId, TOTAL, methodId, null, LocalDateTime.now());
        Long collectionId = collection.getId();
        String source = SettlementEvent.Source.COLLECTION.key(collectionId);
        assertEquals(CollectionStatus.CONFIRMED, collection.getStatus());

        List<CashMovement> income = cashMovements.findBySourceDocumentTypeAndSourceDocumentIdAndStatus(
                TreasuryPolicy.SOURCE_COLLECTION, collectionId, CashMovementStatus.PROCESSED);
        assertEquals(1, income.size());
        Long incomeId = income.get(0).getId();

        Long entryId = inTransaction(() -> {
            AccountsReceivable receivable = receivables.findBySaleId(saleId).orElseThrow();
            assertEquals(AccountsReceivableStatus.PAID, receivable.getStatus());
            assertAmount(TOTAL, receivable.paidAmount().amount());
            assertAmount(BigDecimal.ZERO, receivable.balance().amount());
            assertEquals(InstallmentStatus.PAID, receivable.getInstallments().get(0).getStatus());

            JournalEntry entry = entry(PostingKind.COLLECTION, source);
            assertEquals(JournalEntryStatus.POSTED, entry.getStatus());
            assertBalanced(entry, TOTAL);
            assertDebit(entry, PostingRole.CASH, TOTAL);
            assertCredit(entry, PostingRole.RECEIVABLE, TOTAL);
            return entry.getId();
        });

        collectionService.cancel(collectionId);

        inTransaction(() -> {
            assertEquals(CollectionStatus.CANCELLED, collections.findById(collectionId).orElseThrow().getStatus());

            AccountsReceivable receivable = receivables.findBySaleId(saleId).orElseThrow();
            assertEquals(AccountsReceivableStatus.ACTIVE, receivable.getStatus());
            assertAmount(BigDecimal.ZERO, receivable.paidAmount().amount());
            assertAmount(TOTAL, receivable.balance().amount());
            assertAmount(TOTAL, receivable.getInstallments().get(0).pendingAmount().amount());
            assertEquals(1, receivable.getCollections().size());

            assertEquals(CashMovementStatus.ANNULLED, cashMovements.findById(incomeId).orElseThrow().getStatus());
            List<CashMovement> compensation = cashMovements.findBySourceDocumentTypeAndSourceDocumentIdAndStatus(
                    "REVERSE_OF:" + CashMovementType.INCOME.name(), incomeId, CashMovementStatus.PROCESSED);
            assertEquals(1, compensation.size());
            assertEquals(CashMovementType.COMPENSATION, compensation.get(0).getType());

            JournalEntry original = journalEntries.findById(entryId).orElseThrow();
            assertEquals(JournalEntryStatus.REVERSED, original.getStatus());
            assertNotNull(original.getReversedByEntryId());
            JournalEntry reversal = journalEntries.findById(original.getReversedByEntryId()).orElseThrow();
            assertEquals(JournalEntryStatus.POSTED, reversal.getStatus());
            assertEquals(entryId, reversal.getReversesEntryId());
            assertBalanced(reversal, TOTAL);
            assertDebit(reversal, PostingRole.RECEIVABLE, TOTAL);
            assertCredit(reversal, PostingRole.CASH, TOTAL);
            return null;
        });

        assertThrows(DomainException.class, () -> collectionService.cancel(collectionId));
        assertTrue(collections.existsById(collectionId));
    }
}
