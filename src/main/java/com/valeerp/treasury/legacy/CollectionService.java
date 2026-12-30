package com.valeerp.treasury.legacy;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.Money;
import com.valeerp.sales.SaleCancelled;
import com.valeerp.store.service.model.AccountsReceivable;
import com.valeerp.store.service.model.Collection;
import com.valeerp.store.service.model.CollectionStatus;
import com.valeerp.store.service.model.Sale;
import com.valeerp.store.service.model.SaleStatus;
import com.valeerp.store.service.repository.AccountsReceivableRepository;
import com.valeerp.store.service.repository.CollectionRepository;
import com.valeerp.store.service.repository.SaleRepository;
import com.valeerp.treasury.PaymentMethod;
import com.valeerp.treasury.PaymentMethodService;
import com.valeerp.treasury.SettlementEvent;
import com.valeerp.treasury.TreasuryPolicy;
import com.valeerp.treasury.ledger.AdvanceRepository;
import com.valeerp.treasury.ledger.CounterpartySide;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Registro, confirmación y anulación de cobros sobre la cuenta por cobrar. */
@Service
public class CollectionService {

    private final CollectionRepository collections;
    private final SaleRepository sales;
    private final AccountsReceivableRepository receivables;
    private final PaymentMethodService paymentMethods;
    private final CashMovementService cashMovements;
    private final AdvanceRepository advances;
    private final ApplicationEventPublisher events;

    public CollectionService(CollectionRepository collections, SaleRepository sales,
                             AccountsReceivableRepository receivables, PaymentMethodService paymentMethods,
                             CashMovementService cashMovements, AdvanceRepository advances,
                             ApplicationEventPublisher events) {
        this.collections = collections;
        this.sales = sales;
        this.receivables = receivables;
        this.paymentMethods = paymentMethods;
        this.cashMovements = cashMovements;
        this.advances = advances;
        this.events = events;
    }

    @Transactional
    public Collection register(Long saleId, BigDecimal amount, Long paymentMethodId, String referenceNumber,
                               LocalDateTime collectionDate) {
        Sale sale = sales.findById(saleId)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Venta no encontrada"));
        AccountsReceivable receivable = sale.getAccountsReceivable();
        if (receivable == null) {
            throw new DomainException("La venta no tiene cuenta por cobrar asociada");
        }
        PaymentMethod paymentMethod = paymentMethods.require(paymentMethodId);
        if (sale.getStatus() == SaleStatus.CANCELADA) {
            throw new DomainException("No se puede registrar cobros en una venta CANCELADA");
        }
        String currency = receivable.getCurrencyCode() == null
                ? TreasuryPolicy.DEFAULT_CURRENCY.code() : receivable.getCurrencyCode();
        Collection collection = collections.saveAndFlush(Collection.confirm(
                sale, receivable, Money.of(amount, currency), paymentMethod, referenceNumber, collectionDate));
        apply(collection, receivable);
        return collection;
    }

    @Transactional
    public Collection confirm(Long id) {
        Collection collection = require(id);
        collection.markConfirmed();
        apply(collection, collection.getAccountsReceivable());
        return collection;
    }

    /** Anula el cobro, repone el saldo de la CxC y revierte caja y asiento. */
    @Transactional
    public Collection cancel(Long id) {
        Collection collection = require(id);
        if (advances.hasApplication(id, CounterpartySide.CUSTOMER)) {
            throw new DomainException("Un cobro generado por un anticipo se gestiona desde el anticipo");
        }
        AccountsReceivable receivable = collection.getAccountsReceivable();
        boolean confirmed = collection.getStatus() == CollectionStatus.CONFIRMED;
        receivable.cancelPayment(collection);
        collections.save(collection);
        receivables.saveAndFlush(receivable);
        if (confirmed) {
            reverse(collection);
        }
        return collection;
    }

    /** Al anular una venta se revierten caja y asiento de sus cobros confirmados. */
    @EventListener
    @Transactional
    public void onSaleCancelled(SaleCancelled sale) {
        for (Collection collection : collections.findBySaleId(sale.saleId())) {
            if (collection.getStatus() == CollectionStatus.CONFIRMED
                    && !advances.hasApplication(collection.getId(), CounterpartySide.CUSTOMER)) {
                reverse(collection);
            }
        }
    }

    private void reverse(Collection collection) {
        cashMovements.reverseIncomeFromCollection(collection);
        events.publishEvent(SettlementEvent.reversal(SettlementEvent.Direction.COLLECTION,
                SettlementEvent.Source.COLLECTION, collection.getId(), collection.getCompanyId()));
    }

    @Transactional(readOnly = true)
    public List<Collection> list() {
        return collections.findAll();
    }

    @Transactional(readOnly = true)
    public List<Collection> listBySale(Long saleId) {
        return collections.findBySaleId(saleId);
    }

    private void apply(Collection collection, AccountsReceivable receivable) {
        receivable.applyPayment(collection, null);
        cashMovements.registerIncomeFromCollection(collection, null);
        receivables.saveAndFlush(receivable);
        events.publishEvent(SettlementEvent.collection(SettlementEvent.Source.COLLECTION, collection.getId(),
                collection.getCompanyId(),
                collection.getCollectionDate() == null ? null : collection.getCollectionDate().toLocalDate(),
                collection.money(),
                collection.getPaymentMethod() == null ? null : collection.getPaymentMethod().getId(),
                "Cobro #" + collection.getId() + " de la venta #" + collection.getSale().getId()));
    }

    private Collection require(Long id) {
        return collections.findById(id)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Cobro no encontrado"));
    }
}
