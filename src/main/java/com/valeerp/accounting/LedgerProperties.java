package com.valeerp.accounting;

import com.valeerp.kernel.DomainException;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Códigos de cuenta del ledger local (despliegue). No hardcodear en servicios de dominio.
 */
@ConfigurationProperties(prefix = "valeerp.ledger")
public record LedgerProperties(
        String receivableCode,
        String receivableName,
        String payableCode,
        String payableName,
        String taxCode,
        String taxName,
        String revenueCode,
        String revenueName,
        String expenseCode,
        String expenseName,
        Long defaultCompanyId,
        String inventoryCode,
        String inventoryName,
        String purchaseTaxCode,
        String purchaseTaxName,
        String cogsCode,
        String cogsName,
        String cashCode,
        String cashName,
        String bankCode,
        String bankName
) {

    public Long requireDefaultCompanyId() {
        if (defaultCompanyId == null) {
            throw new DomainException("Configure valeerp.ledger.default-company-id");
        }
        return defaultCompanyId;
    }
}
