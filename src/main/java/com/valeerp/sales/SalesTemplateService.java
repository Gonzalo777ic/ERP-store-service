package com.valeerp.sales;

import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.TimeProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class SalesTemplateService {

    private final SalesTemplateRepository templateRepository;
    private final SaleOrderService saleOrderService;
    private final SaleOrderLineFactory lineFactory;
    private final TimeProvider timeProvider;

    public SalesTemplateService(SalesTemplateRepository templateRepository,
                                SaleOrderService saleOrderService,
                                SaleOrderLineFactory lineFactory,
                                TimeProvider timeProvider) {
        this.templateRepository = templateRepository;
        this.saleOrderService = saleOrderService;
        this.lineFactory = lineFactory;
        this.timeProvider = timeProvider;
    }

    @Transactional
    public SaleOrder duplicate(Long orderId) {
        SaleOrder source = saleOrderService.require(orderId);
        SaleOrder copy = saleOrderService.createQuotation(new SaleOrderCreateRequest(
                source.getPartnerId(), source.getOpportunityId(), source.getCurrency(), null,
                source.getInvoicingPolicy().name(), source.getNotes(),
                source.getBranchId(), source.getWarehouseId()));
        copy.assignCommercialContext(source.getSellerId(), source.getSalesTeamId(),
                source.getTerritoryId(), source.getCommissionRuleId());
        lineFactory.copyAll(copy, source.getLines().stream().map(SaleOrderLineFactory.LineSpec::copyOf).toList());
        copy.applyGlobalDiscount(source.globalDiscountSpec());
        return saleOrderService.saveDraft(copy);
    }

    @Transactional(readOnly = true)
    public List<TemplateView> list() {
        return templateRepository.findByDeletedAtIsNullOrderByNameAsc().stream().map(TemplateView::from).toList();
    }

    @Transactional
    public TemplateView saveFromOrder(Long orderId, String name) {
        SaleOrder order = saleOrderService.require(orderId);
        return TemplateView.from(templateRepository.save(SalesTemplate.from(name, order, timeProvider.now())));
    }

    @Transactional
    public SaleOrder apply(Long templateId, ApplyRequest request) {
        SalesTemplate template = require(templateId);
        if (request == null || request.partnerId() == null) {
            throw new DomainException("El cliente es obligatorio");
        }
        SaleOrder order = saleOrderService.createQuotation(new SaleOrderCreateRequest(
                request.partnerId(), null, template.getCurrency(), null,
                template.getInvoicingPolicy().name(), template.getNotes()));
        order.assignCommercialContext(request.sellerId(), null, null, null);
        lineFactory.copyAll(order, template.getLines().stream().map(SalesTemplate.Line::toSpec).toList());
        order.applyGlobalDiscount(template.globalDiscount());
        return saleOrderService.saveDraft(order);
    }

    @Transactional
    public void retire(Long templateId) {
        SalesTemplate template = require(templateId);
        template.retire(Actors.currentActor(), timeProvider.now());
        templateRepository.save(template);
    }

    private SalesTemplate require(Long id) {
        return templateRepository.findById(id)
                .filter(template -> !template.isRetired())
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Plantilla no encontrada"));
    }

    public record SaveRequest(Long saleOrderId, String name) {
    }

    public record ApplyRequest(Long partnerId, Long sellerId) {
    }

    public record TemplateLineView(Long productId, String productName, int quantity) {
    }

    public record TemplateView(Long id, String name, String currency, String invoicingPolicy, String notes,
                               Instant createdAt, List<TemplateLineView> lines,
                               String createdBy, java.time.Instant updatedAt, String updatedBy) {
        static TemplateView from(SalesTemplate template) {
            return new TemplateView(template.getId(), template.getName(), template.getCurrency(),
                    template.getInvoicingPolicy().name(), template.getNotes(), template.getCreatedAt(),
                    template.getLines().stream()
                            .map(line -> new TemplateLineView(line.getProductId(), line.getProductName(),
                                    line.getQuantity()))
                            .toList(),
                    template.getCreatedBy(), template.getUpdatedAt(), template.getUpdatedBy());
        }
    }
}
