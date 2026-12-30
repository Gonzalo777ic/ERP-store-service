package com.valeerp.sales.client;

public final class ClientCatalogDtos {

    private ClientCatalogDtos() {
    }

    public record NamedWrite(String code, String name) {
    }

    public record SectorResponse(Long id, String code, String name,
        java.time.Instant createdAt, String createdBy, java.time.Instant updatedAt, String updatedBy) {
        static SectorResponse from(ClientSector sector) {
            return new SectorResponse(sector.getId(), sector.getCode(), sector.getName(),
                sector.getCreatedAt(), sector.getCreatedBy(), sector.getUpdatedAt(), sector.getUpdatedBy());
        }
    }

    public record SubsectorWrite(Long sectorId, String code, String name) {
    }

    public record SubsectorResponse(Long id, Long sectorId, String code, String name,
        java.time.Instant createdAt, String createdBy, java.time.Instant updatedAt, String updatedBy) {
        static SubsectorResponse from(ClientSubsector row) {
            return new SubsectorResponse(row.getId(), row.getSectorId(), row.getCode(), row.getName(),
                row.getCreatedAt(), row.getCreatedBy(), row.getUpdatedAt(), row.getUpdatedBy());
        }
    }
}
