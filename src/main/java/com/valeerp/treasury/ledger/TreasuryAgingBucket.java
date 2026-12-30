package com.valeerp.treasury.ledger;

import com.valeerp.kernel.AgingBucket;
import com.valeerp.treasury.TreasuryPolicy;

/**
 * Tramos de antigüedad 30/60/90. Reutiliza {@link AgingBucket} hasta 60 días
 * y divide su último tramo en 61–90 y más de 90.
 */
public enum TreasuryAgingBucket {
    CURRENT(AgingBucket.CURRENT.label()),
    D1_30(AgingBucket.D1_30.label()),
    D31_60(AgingBucket.D31_60.label()),
    D61_90((AgingBucket.Limits.SECOND_DAYS + 1) + "–" + TreasuryPolicy.AGING_THIRD_LIMIT_DAYS + " días"),
    D90_PLUS("Más de " + TreasuryPolicy.AGING_THIRD_LIMIT_DAYS + " días");

    private final String label;

    TreasuryAgingBucket(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static TreasuryAgingBucket of(long daysOverdue) {
        return switch (AgingBucket.of(daysOverdue)) {
            case CURRENT -> CURRENT;
            case D1_30 -> D1_30;
            case D31_60 -> D31_60;
            case D61_PLUS -> daysOverdue <= TreasuryPolicy.AGING_THIRD_LIMIT_DAYS ? D61_90 : D90_PLUS;
        };
    }
}
