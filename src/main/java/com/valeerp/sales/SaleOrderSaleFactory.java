package com.valeerp.sales;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.access.PermissionGuard;
import com.valeerp.partner.DocumentType;
import com.valeerp.partner.Partner;
import com.valeerp.partner.PartnerCustomerProfile;
import com.valeerp.partner.PartnerCustomerProfileRepository;
import com.valeerp.partner.PartnerService;
import com.valeerp.sales.SaleOrderIssuer.OrderSale;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Traduce un pedido confirmado a la venta que debe emitirse. */
@Component
public class SaleOrderSaleFactory {

    private final SaleOrderIssuer issuer;
    private final PartnerService partners;
    private final PartnerCustomerProfileRepository profiles;
    private final TaxRateService taxRates;
    private final PermissionGuard guard;

    public SaleOrderSaleFactory(SaleOrderIssuer issuer, PartnerService partners,
                                PartnerCustomerProfileRepository profiles, TaxRateService taxRates,
                                PermissionGuard guard) {
        this.issuer = issuer;
        this.partners = partners;
        this.profiles = profiles;
        this.taxRates = taxRates;
        this.guard = guard;
    }

    public void issue(SaleOrder order) {
        if (!order.total().isPositive()) {
            throw new DomainException("El pedido debe tener un total mayor que cero");
        }
        Partner partner = partners.require(order.getPartnerId());
        String currency = order.getCurrency();
        Money zero = Money.zero(currency);
        List<RegisterSale.Line> lines = new ArrayList<>();
        List<PricedLine> priced = new ArrayList<>();
        for (SaleOrderLine line : order.getLines()) {
            Long taxRateId = line.getTaxRateId() != null ? line.getTaxRateId()
                    : taxRates.requireByCatalogCode(SalesPolicy.DEFAULT_TAX_CATALOG_CODE).getId();
            lines.add(new RegisterSale.Line(line.getProductId(), line.getQuantity(), taxRateId, null));
            priced.add(new PricedLine(line.grossMoney(), zero, line.promotionAndLineDiscountMoney(),
                    Money.of(line.getGlobalDiscountShare(), currency), line.totalMoney(), line.taxMoney(),
                    Money.of(line.getBaseAmount(), currency), line.getTaxRate()));
        }
        int creditDays = partner.getPaymentTerm() == null ? 0 : partner.getPaymentTerm().getDaysDue();
        Long saleId = issuer.issue(new OrderSale(partner.getId(), partner.getDocumentType() == DocumentType.RUC,
                creditDays, sellerOf(order),
                LocalDateTime.ofInstant(order.getConfirmedAt(), SalesPolicy.BUSINESS_ZONE),
                order.getSalesTeamId(), order.getTerritoryId(), order.getCommissionRuleId(),
                order.getBranchId(), order.getWarehouseId(),
                lines, SaleTotals.settled(priced)));
        order.linkSale(saleId);
    }

    private Long sellerOf(SaleOrder order) {
        if (order.getSellerId() != null) {
            return order.getSellerId();
        }
        return profiles.findById(order.getPartnerId())
                .map(PartnerCustomerProfile::getSalespersonUserId)
                .or(guard::currentUserId)
                .orElseThrow(() -> new DomainException("Asigna un vendedor al pedido antes de confirmarlo"));
    }
}
