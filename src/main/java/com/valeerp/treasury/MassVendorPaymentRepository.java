package com.valeerp.treasury;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MassVendorPaymentRepository extends JpaRepository<MassVendorPayment, Long> {

    Page<MassVendorPayment> findByCompanyId(Long companyId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from MassVendorPayment b where b.id = :id")
    Optional<MassVendorPayment> findForUpdate(@Param("id") Long id);
}
