package com.valeerp.sales;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SalesTemplateRepository extends JpaRepository<SalesTemplate, Long> {

    List<SalesTemplate> findByDeletedAtIsNullOrderByNameAsc();
}
