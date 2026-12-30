package com.valeerp.dashboard;

import com.valeerp.dashboard.DashboardDtos.Kpis;
import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardKpiController {

    private final DashboardKpiService service;

    public DashboardKpiController(DashboardKpiService service) {
        this.service = service;
    }

    @RequiresPermission(WritePermission.REPORTS_DASHBOARD_READ)
    @GetMapping("/kpis")
    public Kpis kpis(@RequestParam(required = false) List<String> widgets) {
        return service.kpis(widgets);
    }
}
