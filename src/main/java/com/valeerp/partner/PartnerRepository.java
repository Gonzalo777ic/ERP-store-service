package com.valeerp.partner;

import com.valeerp.kernel.company.CompanyContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PartnerRepository extends JpaRepository<Partner, Long>, JpaSpecificationExecutor<Partner> {

    Page<Partner> findAll(Pageable pageable);

    Page<Partner> findByPartnerType(PartnerType partnerType, Pageable pageable);

    Optional<Partner> findByDocumentTypeAndDocumentNumber(DocumentType documentType, String documentNumber);

    boolean existsByDocumentTypeAndDocumentNumber(DocumentType documentType, String documentNumber);

    /** Incluye partners dados de baja para que los documentos históricos conserven el nombre. */
    default List<PartnerNameProjection> findNamesIncludingRetired(Collection<Long> ids) {
        return findNamesIncludingRetired(ids, CompanyContext.current());
    }

    @Query(value = "select id, name from partners where id in (:ids) and company_id = :companyId", nativeQuery = true)
    List<PartnerNameProjection> findNamesIncludingRetired(@Param("ids") Collection<Long> ids,
                                                          @Param("companyId") Long companyId);

    interface PartnerNameProjection {
        Long getId();

        String getName();
    }
}
