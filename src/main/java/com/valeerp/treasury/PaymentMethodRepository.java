package com.valeerp.treasury;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentMethodRepository extends JpaRepository<PaymentMethod, Long> {

    List<PaymentMethod> findByDeletedAtIsNullOrderByNameAsc();

    Optional<PaymentMethod> findByIdAndDeletedAtIsNull(Long id);

    Optional<PaymentMethod> findByCodeAndDeletedAtIsNull(String code);

    boolean existsByCodeAndDeletedAtIsNull(String code);
}
