package com.valeerp.sales.client;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface SalesClientRepository extends JpaRepository<SalesClient, Long> {

    List<SalesClient> findByDeletedAtIsNullOrderByLegalNameAsc();

    Optional<SalesClient> findByDocumentNumberAndDeletedAtIsNull(String documentNumber);

    List<SalesClient> findByPartnerIdOrderByIdAsc(Long partnerId);

    List<SalesClient> findByPartnerIdIsNullOrderByIdAsc();

    @Query(value = "select * from sales_clients where partner_id is null and deleted_at is not null order by id",
            nativeQuery = true)
    List<SalesClient> findRetiredUnlinked();
}
