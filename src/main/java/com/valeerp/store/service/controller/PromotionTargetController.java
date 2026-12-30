package com.valeerp.store.service.controller;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.kernel.Actors;
import com.valeerp.kernel.error.ApiProblemException;
import com.valeerp.store.service.model.PromotionTarget;
import com.valeerp.store.service.model.StoreMasterData;
import com.valeerp.store.service.repository.PromotionRepository;
import com.valeerp.store.service.repository.PromotionTargetRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/store/promotion-targets")
@RequiredArgsConstructor
public class PromotionTargetController {

    private final PromotionTargetRepository targetRepository;
    private final PromotionRepository promotionRepository;

    /**  GET /api/store/promotion-targets/by-promotion/{promotionId} - Targets de una promoción */
    @GetMapping("/by-promotion/{promotionId}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<List<PromotionTarget>> getTargetsByPromotion(@PathVariable Long promotionId) {
        return ResponseEntity.ok(targetRepository.findByPromotionIdAndDeletedAtIsNull(promotionId));
    }

    /** Reemplaza los targets de una promoción dando de baja los anteriores. */
    @RequiresPermission(WritePermission.SALES_PROMOTION_WRITE)
    @PostMapping("/bulk-update/{promotionId}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public ResponseEntity<List<PromotionTarget>> bulkUpdateTargets(
            @PathVariable Long promotionId,
            @RequestBody List<StoreMasterData.PromotionTargetRequest> newTargets) {
        if (!promotionRepository.existsById(promotionId)) {
            throw ApiProblemException.notFound("Promoción no encontrada");
        }
        String actor = Actors.current();
        Instant now = Instant.now();
        List<PromotionTarget> previous = targetRepository.findByPromotionIdAndDeletedAtIsNull(promotionId);
        previous.forEach(target -> target.retire(actor, now));
        targetRepository.saveAllAndFlush(previous);
        List<PromotionTarget> savedTargets = targetRepository.saveAll(newTargets.stream()
                .map(target -> PromotionTarget.of(promotionId, target.targetType(), target.targetId()))
                .toList());
        return ResponseEntity.ok(savedTargets);
    }

    /**  DELETE /api/store/promotion-targets/{id} - Da de baja un target individual */
    @RequiresPermission(WritePermission.SALES_PROMOTION_WRITE)
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<Void> deleteTarget(@PathVariable Long id) {
        PromotionTarget target = targetRepository.findById(id)
                .orElseThrow(() -> ApiProblemException.notFound("Objetivo de promoción no encontrado"));
        target.retire(Actors.current(), Instant.now());
        targetRepository.save(target);
        return ResponseEntity.noContent().build();
    }
}
