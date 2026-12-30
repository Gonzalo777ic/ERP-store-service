package com.valeerp.sales;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SaleOrderRepository extends JpaRepository<SaleOrder, Long> {

    List<SaleOrder> findByNotesOrderByIdAsc(String notes);

    Page<SaleOrder> findByPartnerId(Long partnerId, Pageable pageable);

    Page<SaleOrder> findByStatus(SaleOrderStatus status, Pageable pageable);

    Page<SaleOrder> findByPartnerIdAndStatus(Long partnerId, SaleOrderStatus status, Pageable pageable);

    Page<SaleOrder> findByOpportunityId(Long opportunityId, Pageable pageable);

    List<SaleOrder> findByStatusAndExpiredAtIsNullAndValidUntilBefore(SaleOrderStatus status, Instant now);

    List<SaleOrder> findBySellerIdAndStatusAndConfirmedAtGreaterThanEqualAndConfirmedAtLessThan(
            Long sellerId, SaleOrderStatus status, Instant from, Instant to);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from SaleOrder o where o.id = :id")
    Optional<SaleOrder> findLockedById(@Param("id") Long id);

    @Query("select max(d.number) from SaleOrderDocument d where d.series = :series")
    Optional<String> findMaxCommercialDocumentNumber(@Param("series") String series);
}
