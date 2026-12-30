package com.valeerp.accounting.budget;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BudgetRepository extends JpaRepository<Budget, Long> {

    List<Budget> findByCompanyIdOrderByIdDesc(Long companyId);
}
