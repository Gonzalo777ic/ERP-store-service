package com.valeerp.treasury.ledger;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AdvanceRepository extends JpaRepository<Advance, Long> {

    Page<Advance> findByCompanyIdAndSide(Long companyId, CounterpartySide side, Pageable pageable);

    List<Advance> findByCompanyIdAndSideAndCounterpartyIdAndStatusNot(Long companyId, CounterpartySide side,
                                                                     Long counterpartyId, AdvanceStatus status);

    List<Advance> findByCompanyIdAndSideAndStatus(Long companyId, CounterpartySide side, AdvanceStatus status);

    @Query("""
            select count(app) > 0 from AdvanceApplication app
            where app.settlementId = :settlementId and app.advance.side = :side
            """)
    boolean hasApplication(@Param("settlementId") Long settlementId, @Param("side") CounterpartySide side);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Advance a where a.id = :id")
    Optional<Advance> findForUpdate(@Param("id") Long id);
}
