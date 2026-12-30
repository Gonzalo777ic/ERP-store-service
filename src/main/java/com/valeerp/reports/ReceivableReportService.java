package com.valeerp.reports;

import com.valeerp.kernel.AgingBucket;
import com.valeerp.kernel.Money;
import com.valeerp.reports.ReceivableReportSource.OpenReceivable;
import com.valeerp.reports.ReportDtos.ArAgingBucket;
import com.valeerp.reports.ReportDtos.ArKpiDocument;
import com.valeerp.reports.ReportDtos.ArKpiReport;
import com.valeerp.reports.ReportDtos.ReportMoney;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
public class ReceivableReportService {

    private final ReceivableReportSource receivableSource;
    private final Clock clock;

    public ReceivableReportService(ReceivableReportSource receivableSource, Clock clock) {
        this.receivableSource = receivableSource;
        this.clock = clock;
    }

    public ArKpiReport report() {
        LocalDate today = ReportPolicy.today(clock);
        Map<AgingBucket, Money> balances = new EnumMap<>(AgingBucket.class);
        Map<AgingBucket, Integer> counts = new EnumMap<>(AgingBucket.class);
        Money open = ReportPolicy.zero();
        Money overdue = ReportPolicy.zero();
        int overdueCount = 0;
        List<ArKpiDocument> documents = new ArrayList<>();

        for (OpenReceivable receivable : receivableSource.openReceivables()) {
            long daysOverdue = Math.max(0, ChronoUnit.DAYS.between(receivable.dueDate(), today));
            AgingBucket bucket = AgingBucket.of(daysOverdue);
            balances.merge(bucket, receivable.balance(), Money::plus);
            counts.merge(bucket, 1, Integer::sum);
            open = open.plus(receivable.balance());
            ReceivableReportStatus status;
            if (daysOverdue > 0) {
                status = ReceivableReportStatus.OVERDUE;
                overdue = overdue.plus(receivable.balance());
                overdueCount++;
            } else if (receivable.paid().isPositive()) {
                status = ReceivableReportStatus.PARTIAL;
            } else {
                status = ReceivableReportStatus.OPEN;
            }
            documents.add(new ArKpiDocument(
                    receivable.id(),
                    receivable.documentNumber(),
                    receivable.partnerName(),
                    receivable.dueDate(),
                    ReportMoney.of(receivable.balance()),
                    daysOverdue,
                    status
            ));
        }
        documents.sort(Comparator.comparing(ArKpiDocument::dueDate).thenComparing(ArKpiDocument::id));

        List<ArAgingBucket> aging = new ArrayList<>();
        for (AgingBucket bucket : AgingBucket.values()) {
            aging.add(new ArAgingBucket(
                    bucket,
                    bucket.label(),
                    counts.getOrDefault(bucket, 0),
                    ReportMoney.of(balances.getOrDefault(bucket, ReportPolicy.zero()))
            ));
        }
        return new ArKpiReport(Instant.now(clock), ReportMoney.of(open), ReportMoney.of(overdue),
                documents.size(), overdueCount, aging, documents);
    }
}
