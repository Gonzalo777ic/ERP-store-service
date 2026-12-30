package com.valeerp.sales;

import com.valeerp.accounting.JournalEntry;
import com.valeerp.accounting.JournalEntryStatus;
import com.valeerp.accounting.posting.PostingKind;
import com.valeerp.accounting.posting.PostingRole;
import com.valeerp.customer.Customer;
import com.valeerp.kernel.DomainException;
import com.valeerp.outbox.IntegrationEvents;
import com.valeerp.outbox.OutboxMessage;
import com.valeerp.outbox.OutboxRepository;
import com.valeerp.outbox.OutboxStatus;
import com.valeerp.store.service.model.AccountsReceivable;
import com.valeerp.store.service.model.AccountsReceivableStatus;
import com.valeerp.store.service.model.Sale;
import com.valeerp.store.service.model.SaleStatus;
import com.valeerp.store.service.repository.AccountsReceivableRepository;
import com.valeerp.store.service.repository.SaleRepository;
import com.valeerp.support.SalesFlowSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class SaleFlowIntegrationTest extends SalesFlowSupport {

    @Autowired
    private SaleRepository sales;
    @Autowired
    private AccountsReceivableRepository receivables;
    @Autowired
    private OutboxRepository outbox;

    @Test
    void confirmedOrderReservesStockOpensReceivableAndPostsJournalEntry() {
        Customer customer = customer();
        SaleOrder draft = quotation(customer);
        assertEquals(SaleOrderStatus.DRAFT, draft.getStatus());
        assertAmount(TOTAL, draft.getTotalAmount());
        verifyNoInteractions(reservations);

        SaleOrder confirmed = saleOrders.confirm(draft.getId());
        assertEquals(SaleOrderStatus.CONFIRMED, confirmed.getStatus());
        Long saleId = confirmed.getSaleId();
        assertNotNull(saleId);

        verify(reservations).reserve(StockClient.SALES, saleId, null,
                List.of(new StockClient.StockLine(PRODUCT_ID, QUANTITY)));
        verify(reservations).confirmQuietly(StockClient.SALES, saleId);

        OutboxMessage message = outbox.findAll().stream()
                .filter(found -> IntegrationEvents.STOCK_ISSUE.equals(found.getEventType())
                        && (StockClient.SALES + "-" + saleId).equals(found.getAggregateKey()))
                .findFirst()
                .orElseThrow();
        assertEquals(OutboxStatus.PENDING, message.getStatus());
        assertEquals(COMPANY_ID, message.getCompanyId());
        assertTrue(message.getPayload().contains("\"productId\":" + PRODUCT_ID));

        inTransaction(() -> {
            Sale sale = sales.findById(saleId).orElseThrow();
            assertEquals(SaleStatus.EMITIDA, sale.getStatus());
            assertEquals(customer.getId(), sale.getClientId());
            assertEquals(USER_ID, sale.getSellerId());
            assertAmount(TOTAL, sale.getTotalAmount());
            assertAmount(BASE, sale.getBaseAmount());
            assertAmount(TAX, sale.getTaxAmount());
            assertEquals(1, sale.getDetails().size());

            AccountsReceivable receivable = receivables.findBySaleId(saleId).orElseThrow();
            assertEquals(AccountsReceivableStatus.ACTIVE, receivable.getStatus());
            assertAmount(TOTAL, receivable.total().amount());
            assertAmount(TOTAL, receivable.balance().amount());
            assertAmount(BigDecimal.ZERO, receivable.paidAmount().amount());
            assertEquals(1, receivable.getInstallments().size());

            JournalEntry entry = entry(PostingKind.SALE, String.valueOf(saleId));
            assertEquals(JournalEntryStatus.POSTED, entry.getStatus());
            assertBalanced(entry, TOTAL);
            assertDebit(entry, PostingRole.RECEIVABLE, TOTAL);
            assertCredit(entry, PostingRole.SALES_TAX, TAX);
            assertCredit(entry, PostingRole.REVENUE, BASE);
            return null;
        });
    }

    @Test
    void rejectedReservationKeepsTheOrderInDraft() {
        SaleOrder draft = quotation(customer());
        long salesBefore = sales.count();
        doThrow(new DomainException("Stock insuficiente")).when(reservations)
                .reserve(eq(StockClient.SALES), anyLong(), isNull(), anyList());
        try {
            assertThrows(DomainException.class, () -> saleOrders.confirm(draft.getId()));
        } finally {
            reset(reservations);
        }
        SaleOrder reloaded = saleOrders.require(draft.getId());
        assertEquals(SaleOrderStatus.DRAFT, reloaded.getStatus());
        assertNull(reloaded.getSaleId());
        assertEquals(salesBefore, sales.count());
    }
}
