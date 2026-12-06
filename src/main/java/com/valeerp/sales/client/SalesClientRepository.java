package com.valeerp.sales.client;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SalesClientRepository extends JpaRepository<SalesClient, Long> {

    List<SalesClient> findByDeletedAtIsNullOrderByLegalNameAsc();

    Optional<SalesClient> findByDocumentNumberAndDeletedAtIsNull(String documentNumber);
}
