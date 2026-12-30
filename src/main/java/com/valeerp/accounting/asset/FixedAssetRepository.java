package com.valeerp.accounting.asset;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FixedAssetRepository extends JpaRepository<FixedAsset, Long> {

    List<FixedAsset> findByCompanyIdOrderByCodeAsc(Long companyId);

    List<FixedAsset> findByCompanyIdAndStatusOrderByCodeAsc(Long companyId, FixedAssetStatus status);

    boolean existsByCompanyIdAndCodeAndStatusNot(Long companyId, String code, FixedAssetStatus status);
}
