package com.valeerp.sales.client;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ClientSectorRepository extends JpaRepository<ClientSector, Long> {

    List<ClientSector> findByDeletedAtIsNullOrderByNameAsc();

    Optional<ClientSector> findByCodeIgnoreCaseAndDeletedAtIsNull(String code);
}
