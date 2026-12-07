package com.valeerp.sales.projection;

import com.valeerp.sales.projection.SalesProjectionDtos.ProjectionResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sales/projection")
public class SalesProjectionController {

    private final SalesProjectionService projectionService;

    public SalesProjectionController(SalesProjectionService projectionService) {
        this.projectionService = projectionService;
    }

    /**
     * Ventas emitidas de los últimos {@link SalesProjectionPolicy#LOOKBACK_MONTHS} meses
     * y proyección mensual para reposición MRP.
     */
    @GetMapping("/products")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_AUDITOR', 'ROLE_INVENTORY_MANAGER')")
    public ProjectionResponse products() {
        return projectionService.projectLookback();
    }
}
