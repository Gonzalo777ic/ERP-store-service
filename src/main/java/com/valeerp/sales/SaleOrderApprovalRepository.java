package com.valeerp.sales;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SaleOrderApprovalRepository extends JpaRepository<SaleOrderApproval, Long> {

    List<SaleOrderApproval> findBySaleOrderIdOrderByApprovedAtDesc(Long saleOrderId);
}
