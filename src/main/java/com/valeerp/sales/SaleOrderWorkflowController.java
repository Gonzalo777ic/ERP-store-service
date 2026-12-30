package com.valeerp.sales;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/sales")
public class SaleOrderWorkflowController {

    private final SaleOrderService saleOrderService;
    private final SaleApprovalService approvalService;
    private final SaleOrderDeliveryService deliveryService;
    private final SalesTemplateService templateService;
    private final SalesCatalogClient catalogClient;
    private final TaxRateService taxRateService;

    public SaleOrderWorkflowController(SaleOrderService saleOrderService,
                                       SaleApprovalService approvalService,
                                       SaleOrderDeliveryService deliveryService,
                                       SalesTemplateService templateService,
                                       SalesCatalogClient catalogClient,
                                       TaxRateService taxRateService) {
        this.saleOrderService = saleOrderService;
        this.approvalService = approvalService;
        this.deliveryService = deliveryService;
        this.templateService = templateService;
        this.catalogClient = catalogClient;
        this.taxRateService = taxRateService;
    }

    @GetMapping("/catalog/products")
    public List<SalesCatalogClient.ProductOption> products(@RequestParam(defaultValue = "") String search) {
        return catalogClient.search(search);
    }

    @GetMapping("/catalog/tax-rates")
    public List<TaxRateResponse> taxRates() {
        return taxRateService.listActive().stream().filter(rate -> !rate.isRetired()).map(TaxRateResponse::from).toList();
    }

    @GetMapping("/access")
    public AccessView access() {
        return new AccessView(SalesAccess.isAdmin());
    }

    @RequiresPermission(WritePermission.SALES_ORDER_CREATE)
    @PostMapping("/quotations")
    @ResponseStatus(HttpStatus.CREATED)
    public SaleOrderResponse createQuotation(@RequestBody QuotationRequest request) {
        return SaleOrderResponse.from(
                saleOrderService.createWithLines(request.header(), request.sellerId(), request.lines()));
    }

    @RequiresPermission(WritePermission.SALES_ORDER_WRITE)
    @PutMapping("/orders/{id}/lines/{lineId}")
    public SaleOrderResponse editLine(@PathVariable Long id, @PathVariable Long lineId,
                                      @RequestBody SaleOrderLineRequest request) {
        return SaleOrderResponse.from(saleOrderService.editLine(id, lineId, request));
    }

    @RequiresPermission(WritePermission.SALES_ORDER_CREATE)
    @PostMapping("/orders/{id}/duplicate")
    @ResponseStatus(HttpStatus.CREATED)
    public SaleOrderResponse duplicate(@PathVariable Long id) {
        return SaleOrderResponse.from(templateService.duplicate(id));
    }

    @GetMapping("/orders/{id}/approvals")
    public SaleApprovalDtos.ApprovalStatus approvals(@PathVariable Long id) {
        return approvalService.status(id);
    }

    @RequiresPermission(WritePermission.SALES_ORDER_WRITE)
    @PostMapping("/orders/{id}/approvals")
    @ResponseStatus(HttpStatus.CREATED)
    public SaleApprovalDtos.ApprovalView approve(@PathVariable Long id,
                                                 @RequestBody SaleApprovalDtos.ApprovalRequest request) {
        return approvalService.approve(id, request.kind(), request.reason());
    }

    @GetMapping("/discount-limits")
    public List<SaleApprovalDtos.DiscountLimitView> discountLimits() {
        return approvalService.limits();
    }

    @RequiresPermission(WritePermission.SALES_DISCOUNT_LIMIT_WRITE)
    @PutMapping("/discount-limits/{role}")
    public SaleApprovalDtos.DiscountLimitView changeDiscountLimit(
            @PathVariable String role, @RequestBody SaleApprovalDtos.DiscountLimitRequest request) {
        return approvalService.changeLimit(role, request.maxPercent());
    }

    @GetMapping("/orders/{id}/deliveries")
    public List<SaleOrderDeliveryService.DeliveryView> deliveries(@PathVariable Long id) {
        return deliveryService.list(id);
    }

    @RequiresPermission(WritePermission.SALES_ORDER_WRITE)
    @PostMapping("/orders/{id}/deliveries")
    @ResponseStatus(HttpStatus.CREATED)
    public SaleOrderDeliveryService.DeliveryView deliver(
            @PathVariable Long id, @RequestBody SaleOrderDeliveryService.DeliveryRequest request) {
        return deliveryService.deliver(id, request);
    }

    public record QuotationRequest(SaleOrderCreateRequest header, Long sellerId, List<SaleOrderLineRequest> lines) {
    }

    public record AccessView(boolean admin) {
    }
}
