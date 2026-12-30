package com.valeerp.accounting.posting;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.valeerp.accounting.posting.AutoPostingService.Line;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.outbox.AccountingEvent;
import com.valeerp.outbox.IntegrationEventHandler;
import com.valeerp.outbox.IntegrationEvents;
import com.valeerp.treasury.SettlementEvent;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

/** Contabiliza compras y costo de ventas recibidos desde inventario. */
@Component
public class InventoryAccountingHandler implements IntegrationEventHandler {

    private static final String RETURN_PREFIX = "RET-";
    private static final String POS_PREFIX = "POS-";

    private final AutoPostingService posting;
    private final SettlementLedgerListener settlements;
    private final ObjectMapper mapper;

    public InventoryAccountingHandler(AutoPostingService posting, SettlementLedgerListener settlements,
                                      ObjectMapper mapper) {
        this.posting = posting;
        this.settlements = settlements;
        this.mapper = mapper;
    }

    @Override
    public Set<String> eventTypes() {
        return Set.of(IntegrationEvents.PURCHASE_POSTED, IntegrationEvents.PURCHASE_CANCELLED,
                IntegrationEvents.PURCHASE_PAID, IntegrationEvents.COGS_RECORDED,
                IntegrationEvents.COGS_RETURNED, IntegrationEvents.COGS_CANCELLED);
    }

    @Override
    public void handle(String eventType, JsonNode payload) {
        AccountingEvent event = read(payload);
        String id = String.valueOf(event.documentId());
        boolean pos = IntegrationEvents.SOURCE_POS.equals(event.source());
        String cogsId = pos ? POS_PREFIX + id : id;
        String saleLabel = pos ? "del ticket POS #" : "de la venta #";
        Long company = event.companyId();
        switch (eventType) {
            case IntegrationEvents.PURCHASE_POSTED -> {
                Money total = money(event, event.total());
                Money tax = money(event, event.tax());
                posting.post(PostingKind.PURCHASE, id, company, event.date(), "Compra " + number(event), List.of(
                        Line.debit(PostingRole.INVENTORY, total.minus(tax)),
                        Line.debit(PostingRole.PURCHASE_TAX, tax),
                        Line.credit(PostingRole.PAYABLE, total)));
            }
            case IntegrationEvents.PURCHASE_CANCELLED -> posting.reverse(PostingKind.PURCHASE, id, company);
            case IntegrationEvents.PURCHASE_PAID -> settlements.onSettlement(SettlementEvent.payment(
                    SettlementEvent.Source.VENDOR_BILL, event.documentId(), company, event.date(),
                    money(event, event.total()), event.paymentMethodId(), "Pago de compra " + number(event)));
            case IntegrationEvents.COGS_RECORDED -> {
                Money cost = money(event, event.total());
                posting.post(PostingKind.COGS, cogsId, company, event.date(), "Costo " + saleLabel + id, List.of(
                        Line.debit(PostingRole.COGS, cost),
                        Line.credit(PostingRole.INVENTORY, cost)));
            }
            case IntegrationEvents.COGS_RETURNED -> {
                Money cost = money(event, event.total());
                posting.post(PostingKind.COGS, RETURN_PREFIX + cogsId, company, event.date(),
                        "Costo de la devolución #" + id + " " + saleLabel + event.relatedDocumentId(), List.of(
                                Line.debit(PostingRole.INVENTORY, cost),
                                Line.credit(PostingRole.COGS, cost)));
            }
            case IntegrationEvents.COGS_CANCELLED -> posting.reverse(PostingKind.COGS, cogsId, company);
            default -> throw new DomainException("Evento contable desconocido: " + eventType);
        }
    }

    private AccountingEvent read(JsonNode payload) {
        try {
            AccountingEvent event = mapper.treeToValue(payload, AccountingEvent.class);
            if (event == null || event.documentId() == null || event.currency() == null) {
                throw new DomainException("Evento contable incompleto");
            }
            return event;
        } catch (JsonProcessingException ex) {
            throw new DomainException("Evento contable inválido: " + ex.getOriginalMessage());
        }
    }

    private static Money money(AccountingEvent event, BigDecimal amount) {
        return amount == null ? Money.zero(event.currency()) : Money.of(amount, event.currency());
    }

    private static String number(AccountingEvent event) {
        return event.documentNumber() == null ? "#" + event.documentId() : event.documentNumber();
    }
}
