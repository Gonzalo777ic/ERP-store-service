package com.valeerp.sales.client;

import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.TimeProvider;
import com.valeerp.sales.client.ClientCatalogDtos.NamedWrite;
import com.valeerp.sales.client.ClientCatalogDtos.SectorResponse;
import com.valeerp.sales.client.ClientCatalogDtos.SubsectorResponse;
import com.valeerp.sales.client.ClientCatalogDtos.SubsectorWrite;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ClientSectorService {

    private final ClientSectorRepository sectorRepository;
    private final ClientSubsectorRepository subsectorRepository;
    private final TimeProvider timeProvider;

    public ClientSectorService(ClientSectorRepository sectorRepository,
                               ClientSubsectorRepository subsectorRepository,
                               TimeProvider timeProvider) {
        this.sectorRepository = sectorRepository;
        this.subsectorRepository = subsectorRepository;
        this.timeProvider = timeProvider;
    }

    @Transactional(readOnly = true)
    public List<SectorResponse> listSectors() {
        return sectorRepository.findByDeletedAtIsNullOrderByNameAsc().stream()
                .map(SectorResponse::from).toList();
    }

    @Transactional
    public SectorResponse createSector(NamedWrite request) {
        sectorRepository.findByCodeIgnoreCaseAndDeletedAtIsNull(request.code())
                .ifPresent(existing -> {
                    throw new DomainException("Ya existe un sector con ese código");
                });
        return SectorResponse.from(sectorRepository.save(ClientSector.open(request.code(), request.name())));
    }

    @Transactional
    public SectorResponse updateSector(Long id, NamedWrite request) {
        ClientSector sector = requireSector(id);
        sector.rename(request.name());
        return SectorResponse.from(sectorRepository.save(sector));
    }

    @Transactional
    public void retireSector(Long id) {
        ClientSector sector = requireSector(id);
        sector.retire(Actors.currentActor(), timeProvider.now());
        sectorRepository.save(sector);
    }

    @Transactional(readOnly = true)
    public List<SubsectorResponse> listSubsectors(Long sectorId) {
        List<ClientSubsector> rows = sectorId == null
                ? subsectorRepository.findByDeletedAtIsNullOrderByNameAsc()
                : subsectorRepository.findBySectorIdAndDeletedAtIsNullOrderByNameAsc(sectorId);
        return rows.stream().map(SubsectorResponse::from).toList();
    }

    @Transactional
    public SubsectorResponse createSubsector(SubsectorWrite request) {
        requireSector(request.sectorId());
        subsectorRepository.findBySectorIdAndCodeIgnoreCaseAndDeletedAtIsNull(request.sectorId(), request.code())
                .ifPresent(existing -> {
                    throw new DomainException("Ya existe un subsector con ese código en el sector");
                });
        return SubsectorResponse.from(subsectorRepository.save(
                ClientSubsector.open(request.sectorId(), request.code(), request.name())));
    }

    @Transactional
    public SubsectorResponse updateSubsector(Long id, NamedWrite request) {
        ClientSubsector row = requireSubsector(id);
        row.rename(request.name());
        return SubsectorResponse.from(subsectorRepository.save(row));
    }

    @Transactional
    public void retireSubsector(Long id) {
        ClientSubsector row = requireSubsector(id);
        row.retire(Actors.currentActor(), timeProvider.now());
        subsectorRepository.save(row);
    }

    ClientSector requireSector(Long id) {
        return sectorRepository.findById(id)
                .filter(sector -> !sector.isRetired())
                .orElseThrow(() -> new DomainException("Sector no encontrado"));
    }

    ClientSubsector requireSubsector(Long id) {
        return subsectorRepository.findById(id)
                .filter(row -> !row.isRetired())
                .orElseThrow(() -> new DomainException("Subsector no encontrado"));
    }
}
