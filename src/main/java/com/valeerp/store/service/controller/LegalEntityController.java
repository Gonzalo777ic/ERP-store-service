package com.valeerp.store.service.controller;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.kernel.Actors;
import com.valeerp.kernel.error.ApiProblemException;
import com.valeerp.store.service.model.LegalEntity;
import com.valeerp.store.service.model.StoreMasterData;
import com.valeerp.store.service.repository.LegalEntityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/store/legal-entities")
@RequiredArgsConstructor
public class LegalEntityController {

    private final LegalEntityRepository repository;

    /** MAESTRO: Listar todas las empresas/personas registradas. */
    @GetMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_USER')")
    public ResponseEntity<List<LegalEntity>> getAll() {
        return ResponseEntity.ok(repository.findAll());
    }

    /** MAESTRO: Obtener una entidad por ID. */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_USER')")
    public ResponseEntity<LegalEntity> getById(@PathVariable Long id) {
        return ResponseEntity.ok(require(id));
    }

    /** MAESTRO: Crear nueva Entidad Legal. */
    @RequiresPermission(WritePermission.ACCOUNTING_LEGAL_ENTITY_CREATE)
    @PostMapping
    @Transactional
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN')")
    public ResponseEntity<LegalEntity> create(@RequestBody StoreMasterData.LegalEntityRequest request) {
        if (repository.existsByTaxId(request.taxId())) {
            throw ApiProblemException.invalid("Ya existe una entidad registrada con el RUC/DNI: " + request.taxId());
        }
        return ResponseEntity.ok(repository.save(LegalEntity.register(request)));
    }

    /** MAESTRO: Actualizar datos de la Entidad Legal. */
    @RequiresPermission(WritePermission.ACCOUNTING_LEGAL_ENTITY_WRITE)
    @PutMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN')")
    public ResponseEntity<LegalEntity> update(@PathVariable Long id,
                                              @RequestBody StoreMasterData.LegalEntityRequest request) {
        LegalEntity existing = require(id);
        if (!existing.getTaxId().equals(request.taxId()) && repository.existsByTaxId(request.taxId())) {
            throw ApiProblemException.invalid("El nuevo RUC/DNI ya pertenece a otra entidad.");
        }
        existing.revise(request);
        return ResponseEntity.ok(repository.save(existing));
    }

    /** MAESTRO: Dar de baja una entidad. */
    @RequiresPermission(WritePermission.ACCOUNTING_LEGAL_ENTITY_UNLINK)
    @DeleteMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        LegalEntity entity = require(id);
        entity.retire(Actors.current(), Instant.now());
        repository.save(entity);
        return ResponseEntity.noContent().build();
    }

    private LegalEntity require(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> ApiProblemException.notFound("Entidad legal no encontrada"));
    }
}
