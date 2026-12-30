package com.valeerp.notification.scan;

import com.valeerp.kernel.company.CompanyIteration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "valeerp.notifications.scan-enabled", havingValue = "true")
public class NotificationScanJob {

    private static final Logger LOG = LoggerFactory.getLogger(NotificationScanJob.class);
    private static final String RECEIVABLES = "accounts_receivable";
    private static final String PAYABLES = "accounts_payable";
    private static final String ORDERS = "sale_orders";

    private final CompanyIteration companies;
    private final NotificationScanService scanner;

    public NotificationScanJob(CompanyIteration companies, NotificationScanService scanner) {
        this.companies = companies;
        this.scanner = scanner;
    }

    @Scheduled(fixedDelayString = "${valeerp.notifications.scan-interval}",
            initialDelayString = "${valeerp.notifications.scan-initial-delay}")
    public void run() {
        scan(RECEIVABLES, scanner::receivables);
        scan(PAYABLES, scanner::payables);
        scan(ORDERS, scanner::quotations);
    }

    private void scan(String table, Runnable action) {
        companies.forEachCompanyIn(table, () -> {
            try {
                action.run();
            } catch (RuntimeException ex) {
                LOG.warn("No se pudieron revisar las notificaciones de {}: {}", table, ex.getMessage());
            }
        });
    }
}
