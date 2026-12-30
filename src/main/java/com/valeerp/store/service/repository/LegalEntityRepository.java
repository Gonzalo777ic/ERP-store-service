package com.valeerp.store.service.repository;

import com.valeerp.store.service.model.LegalEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface LegalEntityRepository extends JpaRepository<LegalEntity, Long> {
    Optional<LegalEntity> findByTaxId(String taxId);
    boolean existsByTaxId(String taxId);

    /** Entidad legal principal de una compañía de identidad, aunque no sea la activa. */
    @Query(value = "select * from legal_entities where company_id = :companyId and deleted_at is null "
            + "order by parent_id nulls first, id limit 1", nativeQuery = true)
    Optional<LegalEntity> findPrincipalOf(@Param("companyId") Long companyId);
}