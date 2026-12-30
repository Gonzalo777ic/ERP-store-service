package com.valeerp.reports;

import com.valeerp.reports.ProductSalesIntegrationService.ProductSales;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** Lectura interna de ventas netas por producto. */
@RestController
@RequestMapping("/api/integration/sales/product-totals")
public class ProductSalesIntegrationController {

    private final ProductSalesIntegrationService service;

    public ProductSalesIntegrationController(ProductSalesIntegrationService service) {
        this.service = service;
    }

    @GetMapping
    public List<ProductSales> totals(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toExclusive) {
        return service.netSales(from, toExclusive);
    }
}
