package com.valeerp.crm;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/crm/pipelines")
public class CrmForecastController {

    private final CrmForecastService forecastService;

    public CrmForecastController(CrmForecastService forecastService) {
        this.forecastService = forecastService;
    }

    @GetMapping("/{id}/forecast")
    public ForecastResponse forecast(@PathVariable Long id) {
        return forecastService.forecast(id);
    }
}
