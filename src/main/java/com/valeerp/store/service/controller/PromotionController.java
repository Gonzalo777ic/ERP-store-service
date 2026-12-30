package com.valeerp.store.service.controller;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.kernel.Actors;
import com.valeerp.kernel.error.ApiProblemException;
import com.valeerp.store.service.model.Promotion;
import com.valeerp.store.service.model.StoreMasterData;
import com.valeerp.store.service.repository.PromotionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/store/promotions")
@RequiredArgsConstructor
public class PromotionController {

    private final PromotionRepository promotionRepository;

    /**  GET /api/store/promotions - Obtener todas las promociones (Admin) */
    @GetMapping
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<List<Promotion>> getAll() {
        return ResponseEntity.ok(promotionRepository.findAll());
    }

    /** GET /api/store/promotions/active - Promociones activas para cálculos de venta. */
    @GetMapping("/active")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_USER')")
    public ResponseEntity<List<Promotion>> getActive() {
        LocalDateTime now = LocalDateTime.now();
        List<Promotion> activePromotions = promotionRepository.findByIsActiveTrueAndStartDateBeforeAndEndDateAfter(now, now);
        return ResponseEntity.ok(activePromotions);
    }

    /**  POST /api/store/promotions - Crear nueva promoción (Admin) */
    @RequiresPermission(WritePermission.SALES_PROMOTION_CREATE)
    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public ResponseEntity<Promotion> create(@RequestBody StoreMasterData.PromotionRequest request) {
        Promotion newPromotion = promotionRepository.saveAndFlush(Promotion.create(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(newPromotion);
    }

    /**  PUT /api/store/promotions/{id} - Actualizar promoción (Admin) */
    @RequiresPermission(WritePermission.SALES_PROMOTION_WRITE)
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public ResponseEntity<Promotion> update(@PathVariable Long id,
                                            @RequestBody StoreMasterData.PromotionRequest request) {
        Promotion existing = require(id);
        existing.revise(request);
        return ResponseEntity.ok(promotionRepository.saveAndFlush(existing));
    }

    /**  DELETE /api/store/promotions/{id} - Dar de baja una promoción (Admin) */
    @RequiresPermission(WritePermission.SALES_PROMOTION_UNLINK)
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        Promotion promotion = require(id);
        promotion.retire(Actors.current(), Instant.now());
        promotionRepository.save(promotion);
        return ResponseEntity.noContent().build();
    }

    private Promotion require(Long id) {
        return promotionRepository.findById(id)
                .orElseThrow(() -> ApiProblemException.notFound("Promoción no encontrada"));
    }
}
