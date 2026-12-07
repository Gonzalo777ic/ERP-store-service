package com.valeerp.sales.projection;

import com.valeerp.sales.projection.SalesProjectionDtos.ProductSold;
import com.valeerp.sales.projection.SalesProjectionDtos.ProjectionResponse;
import com.valeerp.store.service.repository.SaleDetailRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Agrega ventas emitidas de los últimos N meses para proyectar demanda MRP.
 */
@Service
public class SalesProjectionService {

    private final SaleDetailRepository saleDetailRepository;
    private final Clock clock;

    public SalesProjectionService(SaleDetailRepository saleDetailRepository, Clock clock) {
        this.saleDetailRepository = saleDetailRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ProjectionResponse projectLookback() {
        int months = SalesProjectionPolicy.LOOKBACK_MONTHS;
        YearMonth current = YearMonth.from(LocalDate.now(clock));
        LocalDateTime from = current.minusMonths(months).atDay(1).atStartOfDay();
        LocalDateTime toExclusive = current.atDay(1).atStartOfDay();

        List<ProductSold> products = new ArrayList<>();
        for (Object[] row : saleDetailRepository.sumSoldByProductBetween(from, toExclusive)) {
            Long productId = (Long) row[0];
            Number soldRaw = (Number) row[1];
            int sold = soldRaw == null ? 0 : soldRaw.intValue();
            int averageMonthly = (sold + months - 1) / months;
            products.add(new ProductSold(productId, sold, averageMonthly, averageMonthly));
        }

        return new ProjectionResponse(
                months,
                from.toLocalDate().toString(),
                toExclusive.toLocalDate().toString(),
                products
        );
    }
}
