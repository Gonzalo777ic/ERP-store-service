package com.valeerp.sales;

import com.valeerp.kernel.DomainException;
import com.valeerp.partner.PartnerService;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/** Crea líneas de pedido con precio y coste del catálogo. */
@Component
public class SaleOrderLineFactory {

    private final SalesCatalogClient catalogClient;
    private final PartnerService partnerService;
    private final CatalogPromotionService promotionService;
    private final TaxRateService taxRateService;

    public SaleOrderLineFactory(SalesCatalogClient catalogClient,
                                PartnerService partnerService,
                                CatalogPromotionService promotionService,
                                TaxRateService taxRateService) {
        this.catalogClient = catalogClient;
        this.partnerService = partnerService;
        this.promotionService = promotionService;
        this.taxRateService = taxRateService;
    }

    public void add(SaleOrder order, LineSpec spec) {
        addAll(order, List.of(spec));
    }

    /** Copia líneas omitiendo promociones que ya no están vigentes. */
    public void copyAll(SaleOrder order, List<LineSpec> specs) {
        addAll(order, specs.stream()
                .map(spec -> spec.promotionId() == null || promotionService.isActive(spec.promotionId())
                        ? spec
                        : new LineSpec(spec.productId(), spec.quantity(), null, spec.discount(), spec.taxRateId()))
                .toList());
    }

    public void addAll(SaleOrder order, List<LineSpec> specs) {
        if (specs.isEmpty()) {
            return;
        }
        for (LineSpec spec : specs) {
            if (spec.productId() == null) {
                throw new DomainException("El producto de la línea es obligatorio");
            }
        }
        Map<Long, SalesCatalogClient.Quote> quotes = catalogClient.quote(
                specs.stream().map(LineSpec::productId).distinct().toList(),
                partnerService.require(order.getPartnerId()));
        for (LineSpec spec : specs) {
            SalesCatalogClient.Quote quote = SalesCatalogClient.require(quotes, spec.productId());
            PromotionSpec promotion = spec.promotionId() == null
                    ? null
                    : promotionService.requireActive(spec.promotionId()).toSpec();
            var taxRate = spec.taxRateId() != null
                    ? taxRateService.require(spec.taxRateId())
                    : taxRateService.requireByCatalogCode(SalesPolicy.DEFAULT_TAX_CATALOG_CODE);
            SaleOrderLine line = order.addLine(
                    spec.productId(),
                    quote.name(),
                    spec.quantity(),
                    quote.priceIn(order.getCurrency()),
                    promotion,
                    spec.discount(),
                    taxRate.getId(),
                    taxRate.rateAsDecimal()
            );
            line.recordUnitCost(quote.costIn(order.getCurrency()));
        }
    }

    public record LineSpec(Long productId, int quantity, Long promotionId, Discount discount, Long taxRateId) {

        static LineSpec copyOf(SaleOrderLine line) {
            return new LineSpec(line.getProductId(), line.getQuantity(), line.getPromotionId(),
                    line.explicitDiscountSpec(), line.getTaxRateId());
        }
    }
}
