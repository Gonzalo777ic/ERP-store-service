package com.valeerp.outbox;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OutboxRepository extends JpaRepository<OutboxMessage, Long> {

    /** Solo el evento más antiguo sin entregar de cada agregado es elegible. */
    @Query("""
            select m.id from OutboxMessage m
            where m.status = com.valeerp.outbox.OutboxStatus.PENDING
              and m.nextAttemptAt <= :now
              and not exists (
                select 1 from OutboxMessage older
                where older.aggregateKey = m.aggregateKey
                  and older.id < m.id
                  and older.status <> com.valeerp.outbox.OutboxStatus.DELIVERED)
            order by m.id
            """)
    List<Long> findDueIds(@Param("now") Instant now, Pageable page);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from OutboxMessage m where m.id = :id")
    Optional<OutboxMessage> findForUpdate(@Param("id") Long id);

    List<OutboxMessage> findByCompanyIdOrderByIdDesc(Long companyId, Pageable page);

    List<OutboxMessage> findByCompanyIdAndStatusOrderByIdDesc(Long companyId, OutboxStatus status, Pageable page);

    boolean existsByEventTypeAndAggregateKey(String eventType, String aggregateKey);

    long countByCompanyIdAndStatus(Long companyId, OutboxStatus status);
}
