package com.valeerp.receivable;

import com.valeerp.customer.Customer;
import com.valeerp.customer.CustomerRepository;
import com.valeerp.store.service.model.AccountsReceivable;
import com.valeerp.store.service.model.AccountsReceivableStatus;
import com.valeerp.store.service.model.Installment;
import com.valeerp.store.service.model.InstallmentStatus;
import com.valeerp.store.service.model.Sale;
import com.valeerp.store.service.model.SaleStatus;
import com.valeerp.store.service.model.SalesDocument;
import com.valeerp.store.service.model.SalesDocumentStatus;
import com.valeerp.store.service.model.SalesDocumentType;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Datos descriptivos de una CxC para vistas de lectura. */
@Component
public class ReceivableDescriptor {

    private static final String NUMBER_PREFIX = "CXC-";
    private static final String ANONYMOUS_CUSTOMER = "Cliente anónimo";
    private static final String UNKNOWN_CUSTOMER_PREFIX = "Cliente #";
    private static final Set<SalesDocumentType> SALE_DOCUMENTS =
            EnumSet.of(SalesDocumentType.BOLETA, SalesDocumentType.FACTURA, SalesDocumentType.TICKET);
    private static final Set<SalesDocumentStatus> VALID_DOCUMENTS =
            EnumSet.of(SalesDocumentStatus.ISSUED, SalesDocumentStatus.SENT_SUNAT, SalesDocumentStatus.ACCEPTED);

    private final CustomerRepository customerRepository;

    public ReceivableDescriptor(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    public Map<Long, String> customerNames(Collection<AccountsReceivable> receivables) {
        Set<Long> ids = receivables.stream()
                .map(AccountsReceivable::getSale)
                .filter(Objects::nonNull)
                .map(Sale::getClientId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> names = new HashMap<>();
        if (ids.isEmpty()) {
            return names;
        }
        for (Customer customer : customerRepository.findAllById(ids)) {
            names.put(customer.getId(), customer.getFullName());
        }
        return names;
    }

    public static String number(AccountsReceivable receivable) {
        return NUMBER_PREFIX + receivable.getId();
    }

    public static String customerName(Sale sale, Map<Long, String> names) {
        Long clientId = sale.getClientId();
        if (clientId == null) {
            return ANONYMOUS_CUSTOMER;
        }
        return names.getOrDefault(clientId, UNKNOWN_CUSTOMER_PREFIX + clientId);
    }

    public static boolean isOpen(AccountsReceivable receivable) {
        AccountsReceivableStatus status = receivable.getStatus();
        boolean live = status == AccountsReceivableStatus.ACTIVE || status == AccountsReceivableStatus.BAD_DEBT;
        Sale sale = receivable.getSale();
        return live && sale != null && sale.getStatus() != SaleStatus.CANCELADA
                && receivable.balance().isPositive();
    }

    /** Vencimiento de la cuota pendiente más antigua; si no hay, el de la venta. */
    public static LocalDate dueDate(AccountsReceivable receivable) {
        return receivable.getInstallments().stream()
                .filter(ReceivableDescriptor::isPending)
                .map(Installment::getDueDate)
                .min(Comparator.naturalOrder())
                .orElseGet(() -> receivable.getSale().getDueDate().toLocalDate());
    }

    public static boolean isPending(Installment installment) {
        return installment.getStatus() != InstallmentStatus.PAID && installment.pendingAmount().isPositive();
    }

    public static String fiscalNumber(Sale sale) {
        if (sale.getDocuments() == null) {
            return null;
        }
        return sale.getDocuments().stream()
                .filter(document -> SALE_DOCUMENTS.contains(document.getType())
                        && VALID_DOCUMENTS.contains(document.getStatus()))
                .max(Comparator.comparing(SalesDocument::getIssueDate))
                .map(SalesDocument::getFullDocumentId)
                .orElse(null);
    }
}
