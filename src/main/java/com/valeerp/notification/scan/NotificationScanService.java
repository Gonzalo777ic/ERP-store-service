package com.valeerp.notification.scan;

import com.valeerp.notification.CommercialNotifications;
import com.valeerp.notification.NotificationProperties;

import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.partner.PartnerRepository;
import com.valeerp.payable.AccountsPayable;
import com.valeerp.payable.AccountsPayableRepository;
import com.valeerp.payable.PayableInstallment;
import com.valeerp.payable.PayableInstallmentStatus;
import com.valeerp.payable.PayableStatus;
import com.valeerp.receivable.ReceivableDescriptor;
import com.valeerp.reports.ReportPolicy;
import com.valeerp.sales.SaleOrder;
import com.valeerp.sales.SaleOrderRepository;
import com.valeerp.sales.SaleOrderStatus;
import com.valeerp.store.service.model.AccountsReceivable;
import com.valeerp.store.service.model.AccountsReceivableStatus;
import com.valeerp.store.service.repository.AccountsReceivableRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Revisa vencimientos de CxC, CxP y cotizaciones de la compañía activa. */
@Service
public class NotificationScanService {

    private static final String UNKNOWN_PARTNER = "Tercero #";

    private final AccountsReceivableRepository receivables;
    private final AccountsPayableRepository payables;
    private final SaleOrderRepository orders;
    private final PartnerRepository partners;
    private final ReceivableDescriptor descriptor;
    private final CommercialNotifications notifications;
    private final NotificationProperties properties;
    private final Clock clock;

    public NotificationScanService(AccountsReceivableRepository receivables, AccountsPayableRepository payables,
                                   SaleOrderRepository orders, PartnerRepository partners,
                                   ReceivableDescriptor descriptor, CommercialNotifications notifications,
                                   NotificationProperties properties, Clock clock) {
        this.receivables = receivables;
        this.payables = payables;
        this.orders = orders;
        this.partners = partners;
        this.descriptor = descriptor;
        this.notifications = notifications;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public void receivables() {
        LocalDate today = ReportPolicy.today(clock);
        LocalDate limit = today.plusDays(properties.dueWindowDays());
        List<AccountsReceivable> open = receivables.findWithSaleByStatus(AccountsReceivableStatus.ACTIVE).stream()
                .filter(ReceivableDescriptor::isOpen)
                .filter(r -> !ReceivableDescriptor.dueDate(r).isAfter(limit))
                .toList();
        Map<Long, String> names = descriptor.customerNames(open);
        for (AccountsReceivable r : open) {
            LocalDate due = ReceivableDescriptor.dueDate(r);
            notifications.receivableDue(r.getId(), ReceivableDescriptor.number(r),
                    ReceivableDescriptor.customerName(r.getSale(), names), due, r.balance(), due.isBefore(today));
        }
    }

    @Transactional
    public void payables() {
        LocalDate today = ReportPolicy.today(clock);
        LocalDate limit = today.plusDays(properties.dueWindowDays());
        List<AccountsPayable> open = payables.findByCompanyIdAndStatus(CompanyContext.current(), PayableStatus.ACTIVE)
                .stream()
                .filter(p -> p.balance().isPositive() && !dueDate(p).isAfter(limit))
                .toList();
        Map<Long, String> names = partnerNames(open.stream().map(AccountsPayable::getPartnerId).toList());
        for (AccountsPayable p : open) {
            LocalDate due = dueDate(p);
            notifications.payableDue(p.getId(), p.getDocumentNumber(), name(names, p.getPartnerId()), due,
                    p.balance(), due.isBefore(today));
        }
    }

    @Transactional
    public void quotations() {
        Instant now = clock.instant();
        Instant limit = now.plus(properties.quotationWindowDays(), ChronoUnit.DAYS);
        List<SaleOrder> expiring = orders.findByStatusAndExpiredAtIsNullAndValidUntilBefore(SaleOrderStatus.DRAFT,
                limit).stream().filter(o -> o.getValidUntil().isAfter(now)).toList();
        Map<Long, String> names = partnerNames(expiring.stream().map(SaleOrder::getPartnerId).toList());
        for (SaleOrder o : expiring) {
            LocalDate day = LocalDate.ofInstant(o.getValidUntil(), ZoneId.systemDefault());
            notifications.quotationExpiring(o.getId(), o.getSellerId(), name(names, o.getPartnerId()),
                    o.getValidUntil(), day, o.total());
        }
    }

    private static LocalDate dueDate(AccountsPayable payable) {
        return payable.getInstallments().stream()
                .filter(i -> i.getStatus() != PayableInstallmentStatus.PAID && i.pending().isPositive())
                .map(PayableInstallment::getDueDate)
                .min(Comparator.naturalOrder())
                .orElse(payable.getIssueDate());
    }

    private Map<Long, String> partnerNames(Collection<Long> ids) {
        Set<Long> unique = ids.stream().collect(Collectors.toSet());
        Map<Long, String> names = new HashMap<>();
        if (!unique.isEmpty()) {
            partners.findNamesIncludingRetired(unique).forEach(p -> names.put(p.getId(), p.getName()));
        }
        return names;
    }

    private static String name(Map<Long, String> names, Long id) {
        return names.getOrDefault(id, UNKNOWN_PARTNER + id);
    }
}
