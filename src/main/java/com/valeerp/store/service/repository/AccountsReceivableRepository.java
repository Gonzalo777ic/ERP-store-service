package com.valeerp.store.service.repository;

import com.valeerp.store.service.model.AccountsReceivable;
import com.valeerp.store.service.model.AccountsReceivableStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import java.util.List;

public interface AccountsReceivableRepository extends JpaRepository<AccountsReceivable, Long> {
    Optional<AccountsReceivable> findBySaleId(Long saleId);

    List<AccountsReceivable> findByStatus(String status);

    @Query("select r from AccountsReceivable r join fetch r.sale where r.status = :status")
    List<AccountsReceivable> findWithSaleByStatus(@Param("status") AccountsReceivableStatus status);

    @Query("select r from AccountsReceivable r join fetch r.sale s where s.clientId = :clientId order by s.saleDate, r.id")
    List<AccountsReceivable> findByClientId(@Param("clientId") Long clientId);

    @Query("select distinct r.sale.clientId from AccountsReceivable r where r.sale.clientId is not null")
    List<Long> findDistinctClientIds();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from AccountsReceivable r where r.id = :id")
    Optional<AccountsReceivable> findForUpdate(@Param("id") Long id);
}