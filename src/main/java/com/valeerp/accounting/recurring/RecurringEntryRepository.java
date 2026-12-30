package com.valeerp.accounting.recurring;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface RecurringEntryRepository extends JpaRepository<RecurringEntry, Long> {

    List<RecurringEntry> findByCompanyIdOrderByIdDesc(Long companyId);

    List<RecurringEntry> findByStatusAndNextRunDateLessThanEqual(RecurringStatus status, LocalDate date);

    List<RecurringEntry> findByCompanyIdAndStatusAndNextRunDateLessThanEqual(Long companyId, RecurringStatus status,
                                                                             LocalDate date);
}
