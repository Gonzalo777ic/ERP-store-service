package com.valeerp.store.service.model;

import com.valeerp.kernel.DomainException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CreditDocumentTest {

    private static CreditDocument draft() {
        return CreditDocument.draft(null, null, new CreditDocument.Draft(null, null, new BigDecimal("150.00"),
                null, null, null, null, null, null, null, null, null));
    }

    @Test
    void cancellationKeepsTheDocumentAndItsAmount() {
        CreditDocument document = draft();
        document.cancel();
        assertEquals(CreditDocumentStatus.CANCELLED, document.getStatus());
        assertEquals(new BigDecimal("150.00"), document.getAmount());
    }

    @Test
    void cancelledDocumentCannotChangeStatus() {
        CreditDocument document = draft();
        document.changeStatus(CreditDocumentStatus.CANCELLED);
        assertThrows(DomainException.class, () -> document.changeStatus(CreditDocumentStatus.SIGNED));
        assertThrows(DomainException.class, document::cancel);
    }
}
