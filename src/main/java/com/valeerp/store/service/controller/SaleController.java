package com.valeerp.store.service.controller;

import com.valeerp.store.service.service.ReferenceDTO;
import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.kernel.api.PageResponse;
import com.valeerp.kernel.error.ApiProblemException;
import com.valeerp.store.service.model.PaymentConditionEnum;
import com.valeerp.store.service.model.Sale;
import com.valeerp.store.service.model.SaleStatus;
import com.valeerp.store.service.model.SaleTypeEnum;
import com.valeerp.store.service.service.SalePageQuery;
import com.valeerp.store.service.service.SaleService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/store/sales")
@RequiredArgsConstructor
public class SaleController {

    private final SaleService saleService;
    private final SalePageQuery salePageQuery;


    @Data
    public static class SaleRequestDetail {
        private Long productId;
        private BigDecimal unitPrice;
        private Integer quantity;
        /** Ignorado: el agregado calcula el neto. */
        private BigDecimal subtotal;
        private Long taxRateId;
        private Long promotionId;
        private String lineDiscountKind;
        private java.math.BigDecimal lineDiscountValue;
    }

    @Data
    public static class SaleCreationRequest {
        private Long clientId;
        private LocalDateTime saleDate;
        private LocalDate creditStartDate;
        private String type;
        private String paymentCondition;
        private Integer creditDays;
        private Long sellerId;
        private List<SaleRequestDetail> details;
        private Integer numberOfInstallments;
        private String globalDiscountKind;
        private java.math.BigDecimal globalDiscountValue;
        private Long salesTeamId;
        private Long territoryId;
        private Long commissionRuleId;
    }


    @GetMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_USER', 'ROLE_VENDOR')")
    public ResponseEntity<List<Sale>> getAllSales() {
        return ResponseEntity.ok(saleService.findAll());
    }

    @GetMapping("/page")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_USER', 'ROLE_VENDOR')")
    public PageResponse<Sale> page(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) SaleStatus status,
            @RequestParam(required = false) SaleTypeEnum type,
            @RequestParam(required = false) PaymentConditionEnum paymentCondition,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) Long sellerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
        return salePageQuery.page(page, size, sort, new SalePageQuery.Filter(q, status, type, paymentCondition,
                customerId, sellerId, dateFrom, dateTo));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_USER', 'ROLE_VENDOR')")
    public ResponseEntity<Sale> getSaleById(@PathVariable Long id) {
        return saleService.findById(id)
                .map(ResponseEntity::ok)
                .orElseThrow(() -> ApiProblemException.notFound("Venta no encontrada"));
    }

    @GetMapping("/types")
    public ResponseEntity<List<ReferenceDTO>> getSaleTypes() {
        return ResponseEntity.ok(saleService.getSaleTypes());
    }

    @GetMapping("/payment-conditions")
    public ResponseEntity<List<ReferenceDTO>> getPaymentConditions() {
        return ResponseEntity.ok(saleService.getPaymentConditions());
    }

    @RequiresPermission(WritePermission.SALES_SALE_CREATE)
    @PostMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_USER')")
    public ResponseEntity<?> createSale(@RequestBody SaleCreationRequest request) {
        if (request.getDetails() == null) {
            throw ApiProblemException.invalid("La venta debe tener al menos un detalle");
        }
        Sale createdSale = saleService.createSale(new com.valeerp.sales.RegisterSale(
                request.getClientId(),
                request.getSaleDate(),
                request.getCreditStartDate(),
                request.getType(),
                request.getPaymentCondition(),
                request.getCreditDays(),
                request.getSellerId(),
                request.getNumberOfInstallments(),
                request.getGlobalDiscountKind(),
                request.getGlobalDiscountValue(),
                request.getSalesTeamId(),
                request.getTerritoryId(),
                request.getCommissionRuleId(),
                request.getDetails().stream()
                        .map(detail -> new com.valeerp.sales.RegisterSale.Line(
                                detail.getProductId(),
                                detail.getQuantity(),
                                detail.getTaxRateId(),
                                detail.getPromotionId(),
                                detail.getLineDiscountKind(),
                                detail.getLineDiscountValue()))
                        .toList()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(createdSale);
    }

    @RequiresPermission(WritePermission.SALES_SALE_WRITE)
    @PatchMapping("/{id}/cancel")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_USER')")
    public ResponseEntity<Void> cancelSale(@PathVariable Long id) {
        saleService.cancelSale(id);
        return ResponseEntity.ok().build();
    }
}
