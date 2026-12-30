package com.valeerp.sales;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductWarrantyRepository extends JpaRepository<ProductWarranty, Long> {

    List<ProductWarranty> findByDeletedAtIsNullOrderByProductNameAsc();

    Optional<ProductWarranty> findByProductIdAndDeletedAtIsNull(Long productId);
}
