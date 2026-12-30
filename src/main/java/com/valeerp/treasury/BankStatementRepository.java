package com.valeerp.treasury;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BankStatementRepository extends JpaRepository<BankStatement, Long> {

    Page<BankStatement> findByCompanyId(Long companyId, Pageable pageable);

    boolean existsByCompanyIdAndBankAccountIdAndContentHashAndStatusNot(
            Long companyId, Long bankAccountId, String contentHash, BankStatementStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from BankStatement s where s.id = :id")
    Optional<BankStatement> findForUpdate(@Param("id") Long id);

    @Query("select l.matchedMovementId from BankStatementLine l where l.matchedMovementId in :ids")
    List<Long> findMatchedMovementIds(@Param("ids") Collection<Long> ids);
}
