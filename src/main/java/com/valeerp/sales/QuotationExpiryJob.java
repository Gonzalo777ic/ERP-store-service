package com.valeerp.sales;

import com.valeerp.kernel.TimeProvider;
import com.valeerp.kernel.company.CompanyIteration;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;

/** Marca como vencidas las cotizaciones en borrador cuya vigencia terminó. */
@Component
public class QuotationExpiryJob {

    private static final String TABLE = "sale_orders";

    private final SaleOrderRepository saleOrderRepository;
    private final TimeProvider timeProvider;
    private final CompanyIteration companies;
    private final TransactionTemplate transaction;

    public QuotationExpiryJob(SaleOrderRepository saleOrderRepository, TimeProvider timeProvider,
                              CompanyIteration companies, PlatformTransactionManager transactionManager) {
        this.saleOrderRepository = saleOrderRepository;
        this.timeProvider = timeProvider;
        this.companies = companies;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    @Scheduled(fixedDelayString = "${valeerp.sales.quotation-expiry-interval}")
    public void expireDueQuotations() {
        Instant now = timeProvider.now();
        companies.forEachCompanyIn(TABLE, () -> transaction.executeWithoutResult(status -> {
            List<SaleOrder> due = saleOrderRepository
                    .findByStatusAndExpiredAtIsNullAndValidUntilBefore(SaleOrderStatus.DRAFT, now);
            due.forEach(order -> order.expireIfDue(now));
            saleOrderRepository.saveAll(due);
        }));
    }

    @Configuration
    @EnableScheduling
    static class SchedulingConfig {
    }
}
