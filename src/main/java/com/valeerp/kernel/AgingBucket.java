package com.valeerp.kernel;

public enum AgingBucket {
    CURRENT("Al día"),
    D1_30("1–" + Limits.FIRST_DAYS + " días"),
    D31_60((Limits.FIRST_DAYS + 1) + "–" + Limits.SECOND_DAYS + " días"),
    D61_PLUS((Limits.SECOND_DAYS + 1) + "+ días");

    private final String label;

    AgingBucket(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static AgingBucket of(long daysOverdue) {
        if (daysOverdue <= 0) {
            return CURRENT;
        }
        if (daysOverdue <= Limits.FIRST_DAYS) {
            return D1_30;
        }
        if (daysOverdue <= Limits.SECOND_DAYS) {
            return D31_60;
        }
        return D61_PLUS;
    }

    /** Días de atraso que cierran cada tramo. */
    public static final class Limits {
        public static final int FIRST_DAYS = 30;
        public static final int SECOND_DAYS = 60;

        private Limits() {
        }
    }
}
