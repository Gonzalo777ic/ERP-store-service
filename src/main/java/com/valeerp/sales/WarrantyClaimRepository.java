package com.valeerp.sales;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface WarrantyClaimRepository extends JpaRepository<WarrantyClaim, Long> {

    List<WarrantyClaim> findAllByOrderByCreatedAtDesc();

    List<WarrantyClaim> findBySaleOrderLineIdAndStatusIn(Long saleOrderLineId, Collection<WarrantyClaimStatus> statuses);
}
