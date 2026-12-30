package com.valeerp.partner;

import com.valeerp.kernel.api.PageQueryFactory;
import com.valeerp.kernel.api.PageResponse;
import com.valeerp.kernel.error.ApiProblemException;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/partners/page")
public class PartnerPageController {

    private static final char ESCAPE = '\\';
    private static final List<String> SEARCHABLE = List.of("name", "tradeName", "documentNumber", "email", "phone");
    private static final Map<String, String> SORTABLE = Map.of(
            "id", "id",
            "name", "name",
            "tradeName", "tradeName",
            "documentNumber", "documentNumber",
            "email", "email",
            "partnerType", "partnerType",
            "createdAt", "createdAt",
            "updatedAt", "updatedAt");
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.ASC, "name");

    private final PartnerRepository repository;
    private final PartnerCustomerProfileRepository profiles;
    private final PageQueryFactory pages;

    public PartnerPageController(PartnerRepository repository, PartnerCustomerProfileRepository profiles,
                                 PageQueryFactory pages) {
        this.repository = repository;
        this.profiles = profiles;
        this.pages = pages;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public PageResponse<PartnerPageItem> page(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) DocumentType documentType,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long priceListId,
            @RequestParam(required = false) Long paymentTermId,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
        if (dateFrom != null && dateTo != null && dateFrom.isAfter(dateTo)) {
            throw ApiProblemException.invalid("La fecha inicial no puede ser posterior a la final");
        }
        Pageable pageable = pages.create(page, size, sort, SORTABLE, DEFAULT_SORT);
        PartnerType partnerType = type == null || type.isBlank() ? null : Partner.requireType(type);
        String pattern = PageQueryFactory.likePattern(q);
        ZoneId zone = ZoneId.systemDefault();
        Specification<Partner> specification = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (pattern != null) {
                predicates.add(cb.or(SEARCHABLE.stream()
                        .map(field -> cb.like(cb.lower(root.get(field)), pattern, ESCAPE))
                        .toArray(Predicate[]::new)));
            }
            if (partnerType != null) {
                predicates.add(cb.equal(root.get("partnerType"), partnerType));
            }
            if (documentType != null) {
                predicates.add(cb.equal(root.get("documentType"), documentType));
            }
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            }
            if (priceListId != null) {
                predicates.add(cb.equal(root.get("priceListRef").get("id"), priceListId));
            }
            if (paymentTermId != null) {
                predicates.add(cb.equal(root.get("paymentTerm").get("id"), paymentTermId));
            }
            if (customerId != null) {
                predicates.add(cb.equal(root.get("id"), customerId));
            }
            if (dateFrom != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), dateFrom.atStartOfDay(zone).toInstant()));
            }
            if (dateTo != null) {
                predicates.add(cb.lessThan(root.get("createdAt"), dateTo.plusDays(1).atStartOfDay(zone).toInstant()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<Partner> result = repository.findAll(specification, pageable);
        Map<Long, PartnerCustomerProfile> byPartner = profiles
                .findAllById(result.getContent().stream().map(Partner::getId).toList()).stream()
                .collect(Collectors.toMap(PartnerCustomerProfile::getPartnerId, Function.identity()));
        return PageResponse.from(result.map(partner -> PartnerPageItem.of(partner, byPartner.get(partner.getId()))));
    }
}
