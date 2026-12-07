package com.valeerp.sales.projection;

import java.util.List;

public final class SalesProjectionDtos {

    private SalesProjectionDtos() {
    }

    public record ProductSold(
            Long productId,
            int quantitySold,
            int averageMonthly,
            int projectedNextMonth
    ) {
    }

    public record ProjectionResponse(
            int lookbackMonths,
            String fromInclusive,
            String toExclusive,
            List<ProductSold> products
    ) {
    }
}
