package com.valeerp.kernel.audit;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChangeHistoryRepository extends JpaRepository<ChangeHistoryEntry, Long> {

    List<ChangeHistoryEntry> findByEntityTypeAndEntityIdOrderByOccurredAtDescIdDesc(
            ChangeHistoryEntry.EntityType entityType, Long entityId);
}
