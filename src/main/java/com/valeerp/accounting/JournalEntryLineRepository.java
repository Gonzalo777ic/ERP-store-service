package com.valeerp.accounting;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface JournalEntryLineRepository extends JpaRepository<JournalEntryLine, Long> {

    @Query("""
            select distinct l.accountCode, l.accountName, l.accountClass
            from JournalEntryLine l
            where l.journalEntry.companyId = :companyId
            """)
    List<Object[]> findUsedAccounts(@Param("companyId") Long companyId);
}
