package com.valeerp.crm;

import com.valeerp.kernel.Currency;
import com.valeerp.kernel.DomainException;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.ZoneId;

/**
 * Política de dominio del contexto CRM. Moneda y reglas fijas viven aquí, no en controladores.
 */
public final class CrmPolicy {

    public static final Currency DEFAULT_CURRENCY = Currency.PEN;

    public static final int DEFAULT_STAGE_SEQUENCE_STEP = 10;

    public static final int MIN_PROBABILITY = 0;
    public static final int MAX_PROBABILITY = 100;
    public static final int DEFAULT_OPEN_STAGE_PROBABILITY = MIN_PROBABILITY;

    public static final ZoneId DEFAULT_ZONE = ZoneId.of("America/Lima");

    private CrmPolicy() {
    }

    public static int requireProbability(int probability) {
        if (probability < MIN_PROBABILITY || probability > MAX_PROBABILITY) {
            throw new DomainException("La probabilidad debe estar entre " + MIN_PROBABILITY + " y " + MAX_PROBABILITY);
        }
        return probability;
    }

    public static BigDecimal probabilityFactor(int probability) {
        return BigDecimal.valueOf(requireProbability(probability)).divide(BigDecimal.valueOf(MAX_PROBABILITY));
    }

    public static ZoneId zoneOrDefault(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_ZONE;
        }
        try {
            return ZoneId.of(raw.trim());
        } catch (DateTimeException ex) {
            throw new DomainException("Zona horaria no válida: " + raw);
        }
    }
}
