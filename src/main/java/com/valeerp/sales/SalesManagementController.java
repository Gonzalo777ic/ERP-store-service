package com.valeerp.sales;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/sales")
public class SalesManagementController {

    private final SalesTemplateService templateService;
    private final SalesTargetService targetService;
    private final WarrantyService warrantyService;

    public SalesManagementController(SalesTemplateService templateService,
                                     SalesTargetService targetService,
                                     WarrantyService warrantyService) {
        this.templateService = templateService;
        this.targetService = targetService;
        this.warrantyService = warrantyService;
    }

    @GetMapping("/templates")
    public List<SalesTemplateService.TemplateView> templates() {
        return templateService.list();
    }

    @RequiresPermission(WritePermission.SALES_TEMPLATE_CREATE)
    @PostMapping("/templates")
    @ResponseStatus(HttpStatus.CREATED)
    public SalesTemplateService.TemplateView saveTemplate(@RequestBody SalesTemplateService.SaveRequest request) {
        return templateService.saveFromOrder(request.saleOrderId(), request.name());
    }

    @RequiresPermission(WritePermission.SALES_ORDER_CREATE)
    @PostMapping("/templates/{id}/apply")
    @ResponseStatus(HttpStatus.CREATED)
    public SaleOrderResponse applyTemplate(@PathVariable Long id,
                                           @RequestBody SalesTemplateService.ApplyRequest request) {
        return SaleOrderResponse.from(templateService.apply(id, request));
    }

    @RequiresPermission(WritePermission.SALES_TEMPLATE_UNLINK)
    @PostMapping("/templates/{id}/retire")
    public ResponseEntity<Void> retireTemplate(@PathVariable Long id) {
        templateService.retire(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/targets")
    public List<SalesTargetService.TargetView> targets() {
        return targetService.list();
    }

    @RequiresPermission(WritePermission.SALES_TARGET_CREATE)
    @PostMapping("/targets")
    @ResponseStatus(HttpStatus.CREATED)
    public SalesTargetService.TargetView createTarget(@RequestBody SalesTargetService.TargetRequest request) {
        return targetService.create(request);
    }

    @RequiresPermission(WritePermission.SALES_TARGET_WRITE)
    @PutMapping("/targets/{id}")
    public SalesTargetService.TargetView updateTarget(@PathVariable Long id,
                                                      @RequestBody SalesTargetService.TargetRequest request) {
        return targetService.update(id, request);
    }

    @RequiresPermission(WritePermission.SALES_TARGET_UNLINK)
    @PostMapping("/targets/{id}/retire")
    public ResponseEntity<Void> retireTarget(@PathVariable Long id) {
        targetService.retire(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/warranties")
    public List<WarrantyService.WarrantyView> warranties() {
        return warrantyService.warranties();
    }

    @RequiresPermission(WritePermission.SALES_WARRANTY_CREATE)
    @PostMapping("/warranties")
    @ResponseStatus(HttpStatus.CREATED)
    public WarrantyService.WarrantyView createWarranty(@RequestBody WarrantyService.WarrantyRequest request) {
        return warrantyService.createWarranty(request);
    }

    @RequiresPermission(WritePermission.SALES_WARRANTY_WRITE)
    @PutMapping("/warranties/{id}")
    public WarrantyService.WarrantyView updateWarranty(@PathVariable Long id,
                                                       @RequestBody WarrantyService.WarrantyRequest request) {
        return warrantyService.updateWarranty(id, request);
    }

    @RequiresPermission(WritePermission.SALES_WARRANTY_UNLINK)
    @PostMapping("/warranties/{id}/retire")
    public ResponseEntity<Void> retireWarranty(@PathVariable Long id) {
        warrantyService.retireWarranty(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/warranty-claims")
    public List<WarrantyService.ClaimView> claims() {
        return warrantyService.claims();
    }

    @RequiresPermission(WritePermission.SALES_WARRANTY_CLAIM_CREATE)
    @PostMapping("/warranty-claims")
    @ResponseStatus(HttpStatus.CREATED)
    public WarrantyService.ClaimView openClaim(@RequestBody WarrantyService.ClaimRequest request) {
        return warrantyService.openClaim(request);
    }

    @RequiresPermission(WritePermission.SALES_WARRANTY_CLAIM_WRITE)
    @PostMapping("/warranty-claims/{id}/approve")
    public WarrantyService.ClaimView approveClaim(@PathVariable Long id,
                                                  @RequestBody WarrantyService.ClaimActionRequest request) {
        return warrantyService.approve(id, request.notes());
    }

    @RequiresPermission(WritePermission.SALES_WARRANTY_CLAIM_WRITE)
    @PostMapping("/warranty-claims/{id}/reject")
    public WarrantyService.ClaimView rejectClaim(@PathVariable Long id,
                                                 @RequestBody WarrantyService.ClaimActionRequest request) {
        return warrantyService.reject(id, request.notes());
    }

    @RequiresPermission(WritePermission.SALES_WARRANTY_CLAIM_WRITE)
    @PostMapping("/warranty-claims/{id}/resolve")
    public WarrantyService.ClaimView resolveClaim(@PathVariable Long id,
                                                  @RequestBody WarrantyService.ClaimActionRequest request) {
        return warrantyService.resolve(id, request.notes());
    }
}
