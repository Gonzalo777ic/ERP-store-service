package com.valeerp.sales;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Lectura interna de tasas vigentes para otros contextos. */
@RestController
@RequestMapping("/api/integration/tax-rates")
public class TaxRateIntegrationController {

    private final TaxRateService taxRateService;

    public TaxRateIntegrationController(TaxRateService taxRateService) {
        this.taxRateService = taxRateService;
    }

    @GetMapping
    public List<TaxRateResponse> list() {
        return taxRateService.listActive().stream().map(TaxRateResponse::from).toList();
    }

    @GetMapping("/{id}")
    public TaxRateResponse get(@PathVariable Long id) {
        return TaxRateResponse.from(taxRateService.require(id));
    }
}
