package com.valeerp.pos;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PosReturnRepository extends JpaRepository<PosReturn, Long> {

    List<PosReturn> findByTicketId(Long ticketId);

    Page<PosReturn> findByTicketId(Long ticketId, Pageable pageable);

    @Query("""
            SELECT r FROM PosReturn r
            WHERE r.ticketId IN (SELECT t.id FROM PosTicket t WHERE t.posConfigId = :posConfigId)
            """)
    Page<PosReturn> findByPosConfig(@Param("posConfigId") Long posConfigId, Pageable pageable);

    @Query("""
            SELECT r FROM PosReturn r
            WHERE r.ticketId = :ticketId
              AND r.ticketId IN (SELECT t.id FROM PosTicket t WHERE t.posConfigId = :posConfigId)
            """)
    Page<PosReturn> findByPosConfigAndTicket(@Param("posConfigId") Long posConfigId,
                                             @Param("ticketId") Long ticketId,
                                             Pageable pageable);
}
