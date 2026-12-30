package com.valeerp.accounting.costcenter;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CostCenterRepository extends JpaRepository<CostCenter, Long> {

    List<CostCenter> findByCompanyIdOrderByCodeAsc(Long companyId);

    Optional<CostCenter> findByCompanyIdAndCode(Long companyId, String code);

    @Query(value = """
            SELECT (SELECT COUNT(*) FROM accounting_fixed_assets a
                    WHERE a.cost_center_id = :id AND a.status = 'ACTIVE')
                 + (SELECT COUNT(*) FROM accounting_recurring_lines l
                    JOIN accounting_recurring_entries r ON r.id = l.recurring_id
                    WHERE l.cost_center_id = :id AND r.deleted_at IS NULL AND r.status <> 'FINISHED')
            """, nativeQuery = true)
    long countActiveUsages(@Param("id") Long id);

    /** Incluye centros dados de baja para rotular movimientos históricos. */
    @Query(value = "SELECT id, code, name FROM accounting_cost_centers WHERE company_id = :companyId",
            nativeQuery = true)
    List<Object[]> findLabelsIncludingRetired(@Param("companyId") Long companyId);
}
