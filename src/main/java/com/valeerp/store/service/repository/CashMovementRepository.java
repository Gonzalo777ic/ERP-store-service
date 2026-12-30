package com.valeerp.store.service.repository;

import com.valeerp.store.service.model.CashMovement;
import com.valeerp.store.service.model.CashMovementStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.LocalDateTime;
import com.valeerp.treasury.CashChannel;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

@Repository
public interface CashMovementRepository extends JpaRepository<CashMovement, Long> {

    List<CashMovement> findByMovementDateBetween(LocalDateTime start, LocalDateTime end);

    List<CashMovement> findByCashSessionIdAndStatus(Long cashSessionId, CashMovementStatus status);

    List<CashMovement> findByCashSessionIdOrderByIdDesc(Long cashSessionId);

    List<CashMovement> findBySourceDocumentTypeAndSourceDocumentIdAndStatus(
            String sourceDocumentType, Long sourceDocumentId, CashMovementStatus status);

    List<CashMovement> findByOccurredAtBetween(Instant start, Instant end);

    @Query("SELECT cm FROM CashMovement cm WHERE cm.paymentMethod.id = :methodId AND cm.movementDate BETWEEN :start AND :end")
    List<CashMovement> findByPaymentMethodAndDateRange(
            @Param("methodId") Long methodId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    boolean existsByExternalReference(String externalReference);

    @Query("""
            SELECT cm FROM CashMovement cm
            WHERE cm.bankAccountId = :bankAccountId AND cm.channel = :channel
              AND cm.status = :status AND cm.currencyCode = :currency
              AND cm.occurredAt >= :start AND cm.occurredAt < :end
            ORDER BY cm.occurredAt ASC, cm.id ASC
            """)
    List<CashMovement> findBankMovements(@Param("bankAccountId") Long bankAccountId,
                                         @Param("channel") CashChannel channel,
                                         @Param("status") CashMovementStatus status,
                                         @Param("currency") String currency,
                                         @Param("start") Instant start,
                                         @Param("end") Instant end);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT cm FROM CashMovement cm WHERE cm.id = :id")
    Optional<CashMovement> findForUpdate(@Param("id") Long id);
}
