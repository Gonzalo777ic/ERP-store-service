package com.valeerp.dashboard;

import java.math.BigDecimal;
import java.util.List;

public final class DashboardDtos {

    private DashboardDtos() {
    }

    public record Kpis(List<Widget> widgets) {
    }

    public record Widget(DashboardWidget code, BigDecimal value, String currency, long count, List<Point> series,
                         List<Item> items) {
    }

    public record Point(String label, BigDecimal value) {
    }

    public record Item(Long id, String label, BigDecimal value, String link) {
    }
}
