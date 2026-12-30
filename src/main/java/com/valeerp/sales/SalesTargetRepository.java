package com.valeerp.sales;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface SalesTargetRepository extends JpaRepository<SalesTarget, Long> {

    List<SalesTarget> findByDeletedAtIsNullOrderByPeriodStartDesc();

    List<SalesTarget> findBySellerIdAndDeletedAtIsNullAndPeriodStartLessThanEqualAndPeriodEndGreaterThanEqual(
            Long sellerId, LocalDate end, LocalDate start);
}
