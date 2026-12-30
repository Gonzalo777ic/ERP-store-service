package com.valeerp.support;

import com.valeerp.accounting.JournalEntry;
import com.valeerp.accounting.JournalEntryLine;
import com.valeerp.accounting.JournalEntryRepository;
import com.valeerp.accounting.posting.PostingConfigService;
import com.valeerp.accounting.posting.PostingKind;
import com.valeerp.accounting.posting.PostingRole;
import com.valeerp.customer.Customer;
import com.valeerp.customer.CustomerProfileRequest;
import com.valeerp.customer.CustomerService;
import com.valeerp.sales.SaleOrder;
import com.valeerp.sales.SaleOrderCreateRequest;
import com.valeerp.sales.SaleOrderLineRequest;
import com.valeerp.sales.SaleOrderService;
import com.valeerp.sales.TaxKind;
import com.valeerp.sales.TaxRateRequest;
import com.valeerp.sales.TaxRateService;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Datos y comprobaciones compartidas por los flujos de venta y cobranza. */
public abstract class SalesFlowSupport extends IntegrationTestSupport {

    protected static final int QUANTITY = 2;
    protected static final BigDecimal BASE = new BigDecimal("169.49");
    protected static final BigDecimal TAX = new BigDecimal("30.51");
    protected static final BigDecimal TOTAL = new BigDecimal("200.00");

    @Autowired
    protected SaleOrderService saleOrders;
    @Autowired
    protected JournalEntryRepository journalEntries;
    @Autowired
    private CustomerService customers;
    @Autowired
    private TaxRateService taxRates;
    @Autowired
    private PostingConfigService postingConfig;

    protected Customer customer() {
        String key = unique();
        return customers.register(new CustomerProfileRequest("auth0|" + key, key + "@valeerp.test",
                "Cliente " + key, null, null, null, null));
    }

    protected SaleOrder quotation(Customer customer) {
        Long taxRateId = taxRates.create(new TaxRateRequest("IGV " + unique(), TaxKind.IGV.name(),
                new BigDecimal("0.18"))).getId();
        SaleOrderCreateRequest header = new SaleOrderCreateRequest(customer.getPartnerId(), null, CURRENCY,
                null, null, null);
        SaleOrderLineRequest line = new SaleOrderLineRequest(PRODUCT_ID, null, QUANTITY, null, null, null,
                null, null, taxRateId);
        return saleOrders.createWithLines(header, USER_ID, List.of(line));
    }

    protected JournalEntry entry(PostingKind kind, String source) {
        return journalEntries.findByCompanyIdAndReferenceDocument(COMPANY_ID, kind.reference(source)).stream()
                .filter(found -> found.getReversesEntryId() == null)
                .findFirst()
                .orElseThrow(() -> new AssertionError("No se generó el asiento " + kind.reference(source)));
    }

    protected void assertDebit(JournalEntry entry, PostingRole role, BigDecimal amount) {
        assertAmount(amount, line(entry, role).debit().amount());
    }

    protected void assertCredit(JournalEntry entry, PostingRole role, BigDecimal amount) {
        assertAmount(amount, line(entry, role).credit().amount());
    }

    protected void assertBalanced(JournalEntry entry, BigDecimal total) {
        assertTrue(entry.isBalanced());
        assertAmount(total, entry.totalDebit().amount());
    }

    protected static void assertAmount(BigDecimal expected, BigDecimal actual) {
        assertEquals(0, expected.compareTo(actual), () -> "Se esperaba " + expected + " y se obtuvo " + actual);
    }

    protected static String unique() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private JournalEntryLine line(JournalEntry entry, PostingRole role) {
        String code = postingConfig.accounts(COMPANY_ID).get(role).code();
        return entry.getLines().stream()
                .filter(found -> code.equals(found.getAccountCode()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("El asiento no tiene la cuenta " + code));
    }
}
