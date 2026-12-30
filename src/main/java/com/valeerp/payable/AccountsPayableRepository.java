package com.valeerp.payable;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AccountsPayableRepository extends JpaRepository<AccountsPayable, Long> {

    Page<AccountsPayable> findByCompanyId(Long companyId, Pageable pageable);

    List<AccountsPayable> findByCompanyId(Long companyId, Sort sort);

    @Query("select distinct p.companyId from AccountsPayable p")
    List<Long> findDistinctCompanyIds();

    Optional<AccountsPayable> findBySupplierInvoiceId(Long supplierInvoiceId);

    List<AccountsPayable> findByCompanyIdAndStatus(Long companyId, PayableStatus status);

    List<AccountsPayable> findByCompanyIdAndPartnerIdOrderByIssueDateAscIdAsc(Long companyId, Long partnerId);

    @Query("select distinct p.partnerId from AccountsPayable p where p.companyId = :companyId")
    List<Long> findDistinctPartnerIds(@Param("companyId") Long companyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from AccountsPayable p where p.id = :id")
    Optional<AccountsPayable> findForUpdate(@Param("id") Long id);
}
