package com.valeerp.sales;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SaleOrderDeliveryRepository extends JpaRepository<SaleOrderDelivery, Long> {

    List<SaleOrderDelivery> findBySaleOrderIdOrderByDeliveredAtDesc(Long saleOrderId);
}
