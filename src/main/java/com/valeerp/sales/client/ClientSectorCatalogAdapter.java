package com.valeerp.sales.client;

import com.valeerp.kernel.DomainException;
import com.valeerp.partner.CustomerSectorCatalog;
import org.springframework.stereotype.Component;

@Component
public class ClientSectorCatalogAdapter implements CustomerSectorCatalog {

    private final ClientSectorService sectorService;

    public ClientSectorCatalogAdapter(ClientSectorService sectorService) {
        this.sectorService = sectorService;
    }

    @Override
    public void requireSector(Long sectorId, Long subsectorId) {
        if (sectorId == null) {
            throw new DomainException("El sector es obligatorio");
        }
        if (subsectorId == null) {
            throw new DomainException("El subsector es obligatorio");
        }
        sectorService.requireSector(sectorId);
        if (!sectorService.requireSubsector(subsectorId).getSectorId().equals(sectorId)) {
            throw new DomainException("El subsector no pertenece al sector elegido");
        }
    }
}
