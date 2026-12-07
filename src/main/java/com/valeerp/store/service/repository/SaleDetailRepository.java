package com.valeerp.store.service.repository;

import com.valeerp.store.service.model.SaleDetail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface SaleDetailRepository extends JpaRepository<SaleDetail, Long> {

    List<SaleDetail> findBySaleId(Long saleId);

    @Query("""
            SELECT d.productId, COALESCE(SUM(d.quantity), 0)
            FROM SaleDetail d
            JOIN d.sale s
            WHERE s.status = com.valeerp.store.service.model.SaleStatus.EMITIDA
              AND s.saleDate >= :from
              AND s.saleDate < :to
            GROUP BY d.productId
            ORDER BY d.productId
            """)
    List<Object[]> sumSoldByProductBetween(@Param("from") LocalDateTime from,
                                           @Param("to") LocalDateTime to);
}
