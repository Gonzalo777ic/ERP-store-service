package com.valeerp.dashboard;

import java.util.Locale;
import java.util.Optional;

/** Indicadores del tablero que calcula comercial. */
public enum DashboardWidget {
    SALES_TODAY,
    SALES_MONTH,
    SALES_TREND,
    CASH_BALANCE,
    CASH_FLOW,
    AR_OUTSTANDING,
    AR_OVERDUE,
    AR_AGING;

    /** Vacío para indicadores que pertenecen a otros servicios. */
    public static Optional<DashboardWidget> find(String raw) {
        String code = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        for (DashboardWidget widget : values()) {
            if (widget.name().equals(code)) {
                return Optional.of(widget);
            }
        }
        return Optional.empty();
    }
}
