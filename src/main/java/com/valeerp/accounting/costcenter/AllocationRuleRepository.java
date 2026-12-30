package com.valeerp.accounting.costcenter;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AllocationRuleRepository extends JpaRepository<AllocationRule, Long> {

    List<AllocationRule> findByCompanyIdOrderByAccount_CodeAsc(Long companyId);

    Optional<AllocationRule> findByCompanyIdAndAccount_Code(Long companyId, String accountCode);
}
