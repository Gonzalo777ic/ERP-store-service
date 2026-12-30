package com.valeerp.store.service.service;

import com.valeerp.customer.Customer;
import com.valeerp.kernel.api.PageQueryFactory;
import com.valeerp.kernel.api.PageResponse;
import com.valeerp.kernel.error.ApiProblemException;
import com.valeerp.store.service.model.PaymentConditionEnum;
import com.valeerp.store.service.model.Sale;
import com.valeerp.store.service.model.SaleStatus;
import com.valeerp.store.service.model.SaleTypeEnum;
import com.valeerp.store.service.repository.SaleRepository;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Consulta paginada de ventas. */
@Service
public class SalePageQuery {

    private static final char ESCAPE = '\\';
    private static final Map<String, String> SORTABLE = Map.of(
            "id", "id",
            "saleDate", "saleDate",
            "dueDate", "dueDate",
            "totalAmount", "totalAmount",
            "status", "status",
            "type", "type",
            "paymentCondition", "paymentCondition",
            "customerId", "clientId",
            "sellerId", "sellerId");
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "saleDate");

    private final SaleRepository repository;
    private final PageQueryFactory pages;

    public SalePageQuery(SaleRepository repository, PageQueryFactory pages) {
        this.repository = repository;
        this.pages = pages;
    }

    public record Filter(String q, SaleStatus status, SaleTypeEnum type, PaymentConditionEnum paymentCondition,
                         Long customerId, Long sellerId, LocalDate dateFrom, LocalDate dateTo) {
    }

    @Transactional(readOnly = true)
    public PageResponse<Sale> page(Integer page, Integer size, String sort, Filter filter) {
        if (filter.dateFrom() != null && filter.dateTo() != null && filter.dateFrom().isAfter(filter.dateTo())) {
            throw ApiProblemException.invalid("La fecha inicial no puede ser posterior a la final");
        }
        Pageable pageable = pages.create(page, size, sort, SORTABLE, DEFAULT_SORT);
        return PageResponse.from(repository.findAll(specification(filter), pageable));
    }

    private static Specification<Sale> specification(Filter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (filter.status() != null) {
                predicates.add(cb.equal(root.get("status"), filter.status()));
            }
            if (filter.type() != null) {
                predicates.add(cb.equal(root.get("type"), filter.type()));
            }
            if (filter.paymentCondition() != null) {
                predicates.add(cb.equal(root.get("paymentCondition"), filter.paymentCondition()));
            }
            if (filter.customerId() != null) {
                predicates.add(cb.equal(root.get("clientId"), filter.customerId()));
            }
            if (filter.sellerId() != null) {
                predicates.add(cb.equal(root.get("sellerId"), filter.sellerId()));
            }
            if (filter.dateFrom() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("saleDate"), filter.dateFrom().atStartOfDay()));
            }
            if (filter.dateTo() != null) {
                predicates.add(cb.lessThan(root.get("saleDate"), filter.dateTo().plusDays(1).atStartOfDay()));
            }
            String pattern = PageQueryFactory.likePattern(filter.q());
            if (pattern != null) {
                Subquery<Long> customers = query.subquery(Long.class);
                Root<Customer> customer = customers.from(Customer.class);
                customers.select(customer.get("id")).where(cb.or(
                        cb.like(cb.lower(customer.get("fullName")), pattern, ESCAPE),
                        cb.like(cb.lower(customer.get("documentNumber")), pattern, ESCAPE),
                        cb.like(cb.lower(customer.get("email")), pattern, ESCAPE)));
                List<Predicate> any = new ArrayList<>();
                any.add(root.get("clientId").in(customers));
                String text = filter.q().trim();
                addEnumMatch(any, root.get("type"), SaleTypeEnum.values(), text);
                addEnumMatch(any, root.get("status"), SaleStatus.values(), text);
                addEnumMatch(any, root.get("paymentCondition"), PaymentConditionEnum.values(), text);
                if (text.matches("\\d{1,18}")) {
                    any.add(cb.equal(root.get("id"), Long.valueOf(text)));
                }
                predicates.add(cb.or(any.toArray(Predicate[]::new)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static <E extends Enum<E>> void addEnumMatch(List<Predicate> any, Path<Object> path, E[] values,
                                                         String text) {
        String needle = text.toUpperCase(Locale.ROOT);
        List<E> matches = Arrays.stream(values).filter(value -> value.name().contains(needle)).toList();
        if (!matches.isEmpty()) {
            any.add(path.in(matches));
        }
    }
}
