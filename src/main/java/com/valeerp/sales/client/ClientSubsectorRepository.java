package com.valeerp.sales.client;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ClientSubsectorRepository extends JpaRepository<ClientSubsector, Long> {

    List<ClientSubsector> findBySectorIdAndDeletedAtIsNullOrderByNameAsc(Long sectorId);

    List<ClientSubsector> findByDeletedAtIsNullOrderByNameAsc();

    Optional<ClientSubsector> findBySectorIdAndCodeIgnoreCaseAndDeletedAtIsNull(Long sectorId, String code);
}
