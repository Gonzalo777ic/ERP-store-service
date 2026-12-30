package com.valeerp.partner;

/** Puerto hacia el catálogo de sectores de cliente. */
public interface CustomerSectorCatalog {

    void requireSector(Long sectorId, Long subsectorId);
}
