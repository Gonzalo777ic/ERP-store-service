package com.valeerp.store.service.service;

import com.valeerp.store.service.model.*;
import com.valeerp.store.service.repository.PromotionRepository;
import com.valeerp.store.service.repository.SaleRepository;
import com.valeerp.store.service.repository.TaxRateRepository;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.sales.CatalogClient;
import com.valeerp.sales.Discount;
import com.valeerp.sales.PricedLine;
import com.valeerp.sales.SaleTotals;
import com.valeerp.sales.StockClient;
import com.valeerp.sales.RegisterSale;
import com.valeerp.sales.SaleOrderIssuer;
import com.valeerp.sales.SaleRegistrar;
import com.valeerp.customer.CustomerService;
import com.valeerp.sales.SaleCancelled;
import com.valeerp.sales.SaleConfirmed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SaleService implements SaleOrderIssuer, SaleRegistrar {

    private final SaleRepository saleRepository;
    private final ApplicationEventPublisher events;
    private final CatalogClient catalogClient;
    private final StockClient stockClient;
    private final TaxRateRepository taxRateRepository;
    private final PromotionRepository promotionRepository;
    private final CustomerService customerService;
    private final com.valeerp.sales.CommissionService commissionService;

    @Value("${valeerp.currency}")
    private String currency;

    public List<Sale> findAll() {
        return saleRepository.findAll();
    }

    public Optional<Sale> findById(Long id) {
        return saleRepository.findById(id);
    }

    public List<ReferenceDTO> getSaleTypes() {
        return Arrays.stream(SaleTypeEnum.values())
                .map(st -> new ReferenceDTO(st.name(), st.getDescription()))
                .collect(Collectors.toList());
    }

    public List<ReferenceDTO> getPaymentConditions() {
        return Arrays.stream(PaymentConditionEnum.values())
                .map(pc -> new ReferenceDTO(pc.name(), pc.getDescription()))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public Long register(RegisterSale request) {
        return createSale(request).getId();
    }

    @Transactional
    public Sale createSale(RegisterSale request) {
        log.info("Creando venta. Emisión: {}", request.saleDate());

        if (request.sellerId() == null || request.saleDate() == null) {
            throw new DomainException("Faltan datos obligatorios: vendedor o fecha");
        }
        if (request.details() == null || request.details().isEmpty()) {
            throw new DomainException("La venta debe tener al menos un detalle");
        }

        SaleTypeEnum saleType = SaleTypeEnum.valueOf(request.type().toUpperCase());
        PaymentConditionEnum paymentCondition = PaymentConditionEnum.valueOf(request.paymentCondition().toUpperCase());
        List<PricedLine> drafts = new ArrayList<>();
        for (RegisterSale.Line line : request.details()) {
            CatalogClient.CatalogPrice catalogPrice = catalogClient.get(line.productId());
            TaxRate taxRate = taxRateRepository.findById(line.taxRateId())
                    .orElseThrow(() -> new DomainException("La tasa de impuesto no existe"));
            Promotion promotion = line.promotionId() == null ? null : promotionRepository.findById(line.promotionId()).orElse(null);
            Discount lineDiscount = Discount.optional(line.lineDiscountKind(), line.lineDiscountValue());
            drafts.add(PricedLine.draft(
                    Money.of(catalogPrice.price(), currency),
                    line.quantity(),
                    taxRate.rateAsDecimal(),
                    promotion == null ? null : promotion.getType(),
                    promotion == null ? null : promotion.getDiscountValue(),
                    lineDiscount
            ));
        }
        Discount globalDiscount = Discount.optional(request.globalDiscountKind(), request.globalDiscountValue());
        SaleTotals totals = SaleTotals.compute(drafts, globalDiscount);

        LocalDate finalDueDate = calculateDueDate(request.saleDate(), request.creditStartDate(), request.numberOfInstallments(), paymentCondition);
        LocalDate baseDate = request.creditStartDate() != null
                ? request.creditStartDate()
                : request.saleDate().toLocalDate();
        Sale savedSale = register(request, saleType, paymentCondition, totals, finalDueDate,
                generateInstallments(paymentCondition, request.numberOfInstallments(), baseDate, totals.net()),
                null, null);
        if (request.commissionRuleId() != null) {
            commissionService.accrueForSale(
                    savedSale.getId(),
                    savedSale.getSellerId(),
                    request.commissionRuleId(),
                    totals.base()
            );
        }

        log.info("Venta #{} registrada.", savedSale.getId());
        return savedSale;
    }

    @Override
    @Transactional
    public Long issue(OrderSale order) {
        if (!currency.equals(order.totals().net().currency())) {
            throw new DomainException("La venta solo puede emitirse en " + currency);
        }
        SaleTypeEnum type = order.business() ? SaleTypeEnum.FACTURA : SaleTypeEnum.BOLETA;
        PaymentConditionEnum condition = order.creditDays() > 0
                ? PaymentConditionEnum.CREDITO : PaymentConditionEnum.CONTADO;
        LocalDate dueDate = order.saleDate().toLocalDate().plusDays(Math.max(order.creditDays(), 0));
        RegisterSale request = new RegisterSale(customerService.requireForPartner(order.partnerId()).getId(),
                order.saleDate(), null, type.name(), condition.name(), order.creditDays(), order.sellerId(), 1,
                null, null, order.salesTeamId(), order.territoryId(), order.commissionRuleId(), order.lines());
        Installment installment = Installment.schedule(1, dueDate, order.totals().net());
        return register(request, type, condition, order.totals(), dueDate, List.of(installment),
                order.branchId(), order.warehouseId()).getId();
    }

    private Sale register(RegisterSale request, SaleTypeEnum type, PaymentConditionEnum condition,
                          SaleTotals totals, LocalDate dueDate, List<Installment> installments,
                          Long branchId, Long warehouseId) {
        Sale newSale = Sale.issue(request, type, condition, totals,
                LocalDateTime.of(dueDate, request.saleDate().toLocalTime()));
        List<PricedLine> priced = totals.lines();
        for (int index = 0; index < request.details().size(); index++) {
            newSale.addDetail(request.details().get(index), priced.get(index));
        }

        Sale savedSale = saleRepository.save(newSale);
        Money totalMoney = totals.net();
        AccountsReceivable ar = AccountsReceivable.open(savedSale, totalMoney);
        installments.forEach(ar::addInstallment);
        savedSale.attachReceivable(ar);
        savedSale = saleRepository.save(savedSale);

        stockClient.issue(savedSale.getId(), branchId, "Venta " + savedSale.getId(), request.details().stream()
                .map(line -> new StockClient.StockLine(line.productId(), line.quantity(), warehouseId))
                .toList());
        events.publishEvent(new SaleConfirmed(savedSale.getId(), savedSale.getType().name(),
                savedSale.getSaleDate().toLocalDate(), totalMoney, totals.tax(), totals.base()));
        return savedSale;
    }

    @Transactional
    public void cancelSale(Long id) {
        Sale sale = saleRepository.findById(id)
                .orElseThrow(() -> new DomainException("Venta no encontrada"));
        sale.cancel();
        stockClient.reverse(sale.getId(), StockClient.SALES, "Anulación de venta " + sale.getId());
        events.publishEvent(new SaleCancelled(sale.getId()));
        if (sale.getAccountsReceivable() != null) {
            sale.getAccountsReceivable().cancel();
        }
        saleRepository.save(sale);
    }

    private LocalDate calculateDueDate(LocalDateTime saleDate, LocalDate creditStartDate, Integer numberOfInstallments, PaymentConditionEnum condition) {
        if (condition == PaymentConditionEnum.CONTADO) {
            return saleDate.toLocalDate();
        }
        LocalDate baseDate = creditStartDate != null ? creditStartDate : saleDate.toLocalDate();
        int months = numberOfInstallments != null && numberOfInstallments > 0 ? numberOfInstallments : 1;
        return baseDate.plusMonths(months);
    }

    private List<Installment> generateInstallments(PaymentConditionEnum condition, Integer numberOfInstallments,
                                                   LocalDate baseDate, Money totalAmount) {
        List<Installment> installments = new ArrayList<>();
        if (condition == PaymentConditionEnum.CONTADO) {
            installments.add(Installment.schedule(1, baseDate, totalAmount));
            return installments;
        }
        int n = (numberOfInstallments != null && numberOfInstallments > 0) ? numberOfInstallments : 1;
        BigDecimal share = totalAmount.amount()
                .divide(BigDecimal.valueOf(n), Money.SCALE, Money.ROUNDING);
        Money accumulated = Money.zero(totalAmount.currency());
        for (int i = 1; i <= n; i++) {
            Money current;
            if (i == n) {
                current = totalAmount.minus(accumulated);
            } else {
                current = Money.of(share, totalAmount.currency());
                accumulated = accumulated.plus(current);
            }
            installments.add(Installment.schedule(i, baseDate.plusMonths(i), current));
        }
        return installments;
    }
}