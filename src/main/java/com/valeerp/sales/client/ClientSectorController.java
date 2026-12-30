package com.valeerp.sales.client;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.sales.client.ClientCatalogDtos.NamedWrite;
import com.valeerp.sales.client.ClientCatalogDtos.SectorResponse;
import com.valeerp.sales.client.ClientCatalogDtos.SubsectorResponse;
import com.valeerp.sales.client.ClientCatalogDtos.SubsectorWrite;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/sales/client-sectors")
public class ClientSectorController {

    private final ClientSectorService sectorService;

    public ClientSectorController(ClientSectorService sectorService) {
        this.sectorService = sectorService;
    }

    @GetMapping
    public List<SectorResponse> listSectors() {
        return sectorService.listSectors();
    }

    @RequiresPermission(WritePermission.SALES_CLIENT_SECTOR_CREATE)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SectorResponse createSector(@RequestBody NamedWrite request) {
        return sectorService.createSector(request);
    }

    @RequiresPermission(WritePermission.SALES_CLIENT_SECTOR_WRITE)
    @PutMapping("/{id}")
    public SectorResponse updateSector(@PathVariable Long id, @RequestBody NamedWrite request) {
        return sectorService.updateSector(id, request);
    }

    @RequiresPermission(WritePermission.SALES_CLIENT_SECTOR_UNLINK)
    @PostMapping("/{id}/retire")
    public ResponseEntity<Void> retireSector(@PathVariable Long id) {
        sectorService.retireSector(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/subsectors")
    public List<SubsectorResponse> listSubsectors(@RequestParam(required = false) Long sectorId) {
        return sectorService.listSubsectors(sectorId);
    }

    @RequiresPermission(WritePermission.SALES_CLIENT_SECTOR_CREATE)
    @PostMapping("/subsectors")
    @ResponseStatus(HttpStatus.CREATED)
    public SubsectorResponse createSubsector(@RequestBody SubsectorWrite request) {
        return sectorService.createSubsector(request);
    }

    @RequiresPermission(WritePermission.SALES_CLIENT_SECTOR_WRITE)
    @PutMapping("/subsectors/{id}")
    public SubsectorResponse updateSubsector(@PathVariable Long id, @RequestBody NamedWrite request) {
        return sectorService.updateSubsector(id, request);
    }

    @RequiresPermission(WritePermission.SALES_CLIENT_SECTOR_UNLINK)
    @PostMapping("/subsectors/{id}/retire")
    public ResponseEntity<Void> retireSubsector(@PathVariable Long id) {
        sectorService.retireSubsector(id);
        return ResponseEntity.noContent().build();
    }
}
