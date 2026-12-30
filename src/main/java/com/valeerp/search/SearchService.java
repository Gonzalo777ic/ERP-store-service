package com.valeerp.search;

import com.valeerp.accounting.InvoiceDocument;
import com.valeerp.customer.Customer;
import com.valeerp.customer.CustomerRepository;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.ErpLinks;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.access.PermissionGuard;
import com.valeerp.partner.Partner;
import com.valeerp.partner.PartnerRepository;
import com.valeerp.receivable.ReceivableDescriptor;
import com.valeerp.sales.SaleOrder;
import com.valeerp.store.service.model.AccountsReceivable;
import com.valeerp.store.service.model.Sale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Búsqueda global acotada a la compañía activa y a los permisos del actor. */
@Service
public class SearchService {

    private static final String SEPARATOR = " · ";

    private final SearchQueries queries;
    private final PartnerRepository partners;
    private final CustomerRepository customers;
    private final PermissionGuard permissions;
    private final int defaultLimit;
    private final int maxLimit;
    private final int minLength;

    public SearchService(SearchQueries queries, PartnerRepository partners, CustomerRepository customers,
                         PermissionGuard permissions,
                         @Value("${valeerp.search.default-limit}") int defaultLimit,
                         @Value("${valeerp.search.max-limit}") int maxLimit,
                         @Value("${valeerp.search.min-length}") int minLength) {
        this.queries = queries;
        this.partners = partners;
        this.customers = customers;
        this.permissions = permissions;
        this.defaultLimit = defaultLimit;
        this.maxLimit = maxLimit;
        this.minLength = minLength;
    }

    @Transactional(readOnly = true)
    public List<SearchResult> search(String q, Integer limit) {
        int size = limit == null ? defaultLimit : limit;
        if (size < 1) {
            throw new DomainException("El límite de resultados debe ser positivo");
        }
        size = Math.min(size, maxLimit);
        String term = q == null ? "" : q.trim();
        if (term.length() < minLength) {
            return List.of();
        }
        Set<String> granted = permissions.current();
        List<List<SearchResult>> groups = new ArrayList<>();
        for (SearchType type : SearchType.values()) {
            if (granted.contains(type.permission().code())) {
                groups.add(find(type, term, size));
            }
        }
        List<SearchResult> results = new ArrayList<>();
        for (int index = 0; index < size && results.size() < size; index++) {
            for (List<SearchResult> group : groups) {
                if (index < group.size() && results.size() < size) {
                    results.add(group.get(index));
                }
            }
        }
        return results;
    }

    private List<SearchResult> find(SearchType type, String term, int size) {
        return switch (type) {
            case CUSTOMER -> queries.customers(term, size).stream().map(SearchService::of).toList();
            case SALE -> {
                List<Sale> sales = queries.sales(term, size);
                Map<Long, String> names = customerNames(ids(sales, Sale::getClientId));
                yield sales.stream().map(sale -> of(sale, names)).toList();
            }
            case SALE_ORDER -> {
                List<SaleOrder> orders = queries.saleOrders(term, size);
                Map<Long, String> names = partnerNames(ids(orders, SaleOrder::getPartnerId));
                yield orders.stream().map(order -> of(order, names.get(order.getPartnerId()))).toList();
            }
            case INVOICE -> {
                List<InvoiceDocument> invoices = queries.invoices(term, size);
                Map<Long, String> names = partnerNames(ids(invoices, InvoiceDocument::getPartnerId));
                yield invoices.stream().map(invoice -> new SearchResult(SearchType.INVOICE, invoice.getId(),
                        invoice.getDocumentNumber(),
                        join(names.get(invoice.getPartnerId()), money(invoice.total()), invoice.getStatus().name()),
                        ErpLinks.INVOICES)).toList();
            }
            case RECEIVABLE -> {
                List<AccountsReceivable> receivables = queries.receivables(term, size);
                Map<Long, String> names = customerNames(ids(receivables, r -> r.getSale().getClientId()));
                yield receivables.stream().map(r -> new SearchResult(SearchType.RECEIVABLE, r.getId(),
                        ReceivableDescriptor.number(r),
                        join(ReceivableDescriptor.customerName(r.getSale(), names), money(r.balance()),
                                r.getStatus().name()),
                        ErpLinks.receivable(r.getId()))).toList();
            }
        };
    }

    private static SearchResult of(Partner partner) {
        return new SearchResult(SearchType.CUSTOMER, partner.getId(), partner.getName(),
                join(partner.getDocumentNumber(), partner.getEmail()), ErpLinks.customer(partner.getId()));
    }

    private static SearchResult of(Sale sale, Map<Long, String> names) {
        String fiscal = ReceivableDescriptor.fiscalNumber(sale);
        return new SearchResult(SearchType.SALE, sale.getId(), fiscal == null ? "Venta #" + sale.getId() : fiscal,
                join(ReceivableDescriptor.customerName(sale, names),
                        sale.getSaleDate() == null ? null : sale.getSaleDate().toLocalDate().toString(),
                        sale.getTotalAmount() == null ? null : sale.getTotalAmount().toPlainString(),
                        sale.getStatus() == null ? null : sale.getStatus().name()),
                ErpLinks.SALES_REGISTRY);
    }

    private static SearchResult of(SaleOrder order, String partner) {
        boolean draft = order.getStatus().isDraft();
        String number = order.getCommercialDocument() == null ? "#" + order.getId()
                : order.getCommercialDocument().fullNumber();
        return new SearchResult(SearchType.SALE_ORDER, order.getId(),
                (draft ? "Cotización " : "Pedido ") + number,
                join(partner, money(order.total()), order.getStatus().name()),
                draft ? ErpLinks.quotation(order.getId()) : ErpLinks.saleOrder(order.getId()));
    }

    private Map<Long, String> partnerNames(Set<Long> ids) {
        Map<Long, String> names = new HashMap<>();
        if (!ids.isEmpty()) {
            partners.findNamesIncludingRetired(ids).forEach(p -> names.put(p.getId(), p.getName()));
        }
        return names;
    }

    private Map<Long, String> customerNames(Set<Long> ids) {
        Map<Long, String> names = new HashMap<>();
        if (!ids.isEmpty()) {
            for (Customer customer : customers.findAllById(ids)) {
                names.put(customer.getId(), customer.getFullName());
            }
        }
        return names;
    }

    private static <T> Set<Long> ids(List<T> items, Function<T, Long> id) {
        return items.stream().map(id).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    private static String money(Money money) {
        return money.currency() + " " + money.amount().toPlainString();
    }

    private static String join(String... parts) {
        return Stream.of(parts).filter(part -> part != null && !part.isBlank())
                .collect(Collectors.joining(SEPARATOR));
    }
}
