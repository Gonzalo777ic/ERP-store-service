package com.valeerp.sales;

import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.TimeProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;

@Service
public class WarrantyService {

    private final ProductWarrantyRepository warrantyRepository;
    private final WarrantyClaimRepository claimRepository;
    private final SaleOrderService saleOrderService;
    private final CatalogClient catalogClient;
    private final TimeProvider timeProvider;

    public WarrantyService(ProductWarrantyRepository warrantyRepository,
                           WarrantyClaimRepository claimRepository,
                           SaleOrderService saleOrderService,
                           CatalogClient catalogClient,
                           TimeProvider timeProvider) {
        this.warrantyRepository = warrantyRepository;
        this.claimRepository = claimRepository;
        this.saleOrderService = saleOrderService;
        this.catalogClient = catalogClient;
        this.timeProvider = timeProvider;
    }

    @Transactional(readOnly = true)
    public List<WarrantyView> warranties() {
        return warrantyRepository.findByDeletedAtIsNullOrderByProductNameAsc().stream()
                .map(WarrantyView::from).toList();
    }

    @Transactional
    public WarrantyView createWarranty(WarrantyRequest request) {
        SalesAccess.requireAdmin();
        if (request.productId() == null) {
            throw new DomainException("El producto es obligatorio");
        }
        if (warrantyRepository.findByProductIdAndDeletedAtIsNull(request.productId()).isPresent()) {
            throw new DomainException("El producto ya tiene una garantía configurada");
        }
        String name = catalogClient.get(request.productId()).name();
        return WarrantyView.from(warrantyRepository.save(
                ProductWarranty.define(request.productId(), name, request.durationMonths(), request.terms())));
    }

    @Transactional
    public WarrantyView updateWarranty(Long id, WarrantyRequest request) {
        SalesAccess.requireAdmin();
        ProductWarranty warranty = requireWarranty(id);
        warranty.change(request.durationMonths(), request.terms());
        return WarrantyView.from(warrantyRepository.save(warranty));
    }

    @Transactional
    public void retireWarranty(Long id) {
        SalesAccess.requireAdmin();
        ProductWarranty warranty = requireWarranty(id);
        warranty.retire(Actors.currentActor(), timeProvider.now());
        warrantyRepository.save(warranty);
    }

    @Transactional(readOnly = true)
    public List<ClaimView> claims() {
        return claimRepository.findAllByOrderByCreatedAtDesc().stream().map(ClaimView::from).toList();
    }

    @Transactional
    public ClaimView openClaim(ClaimRequest request) {
        if (request.saleOrderId() == null) {
            throw new DomainException("El pedido original es obligatorio");
        }
        SaleOrder order = saleOrderService.require(request.saleOrderId());
        if (!order.getStatus().isConfirmed()) {
            throw new DomainException("Solo un pedido confirmado admite reclamos de garantía");
        }
        SaleOrderLine line = order.requireLine(request.lineId());
        ProductWarranty warranty = warrantyRepository.findByProductIdAndDeletedAtIsNull(line.getProductId())
                .orElseThrow(() -> new DomainException("El producto " + line.getProductName() + " no tiene garantía"));
        Instant coverageUntil = order.getConfirmedAt().atZone(SalesPolicy.BUSINESS_ZONE)
                .plusMonths(warranty.getDurationMonths()).toInstant();
        WarrantyClaim claim = WarrantyClaim.open(order, line, request.quantity(), request.issue(),
                coverageUntil, timeProvider.now());
        int inProgress = claimRepository.findBySaleOrderLineIdAndStatusIn(line.getId(),
                        EnumSet.of(WarrantyClaimStatus.OPEN, WarrantyClaimStatus.APPROVED))
                .stream().mapToInt(WarrantyClaim::getQuantity).sum();
        if (inProgress + claim.getQuantity() > line.getQuantity()) {
            throw new DomainException("Ya hay reclamos en curso que cubren las unidades de esta línea");
        }
        return ClaimView.from(claimRepository.save(claim));
    }

    @Transactional
    public ClaimView approve(Long id, String notes) {
        SalesAccess.requireAdmin();
        WarrantyClaim claim = requireClaim(id);
        claim.approve(notes, timeProvider.now());
        return ClaimView.from(claimRepository.save(claim));
    }

    @Transactional
    public ClaimView reject(Long id, String notes) {
        SalesAccess.requireAdmin();
        WarrantyClaim claim = requireClaim(id);
        claim.reject(notes, timeProvider.now());
        return ClaimView.from(claimRepository.save(claim));
    }

    @Transactional
    public ClaimView resolve(Long id, String notes) {
        WarrantyClaim claim = requireClaim(id);
        claim.resolve(notes, timeProvider.now());
        return ClaimView.from(claimRepository.save(claim));
    }

    private ProductWarranty requireWarranty(Long id) {
        return warrantyRepository.findById(id)
                .filter(warranty -> !warranty.isRetired())
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Garantía no encontrada"));
    }

    private WarrantyClaim requireClaim(Long id) {
        return claimRepository.findById(id)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Reclamo no encontrado"));
    }

    public record WarrantyRequest(Long productId, Integer durationMonths, String terms) {
    }

    public record WarrantyView(Long id, Long productId, String productName, int durationMonths, String terms,
        java.time.Instant createdAt, String createdBy, java.time.Instant updatedAt, String updatedBy) {
        static WarrantyView from(ProductWarranty warranty) {
            return new WarrantyView(warranty.getId(), warranty.getProductId(), warranty.getProductName(),
                    warranty.getDurationMonths(), warranty.getTerms(),
                    warranty.getCreatedAt(), warranty.getCreatedBy(), warranty.getUpdatedAt(), warranty.getUpdatedBy());
        }
    }

    public record ClaimRequest(Long saleOrderId, Long lineId, Integer quantity, String issue) {
    }

    public record ClaimActionRequest(String notes) {
    }

    public record ClaimView(Long id, Long saleOrderId, Long saleOrderLineId, Long partnerId, Long productId,
                            String productName, int quantity, String issue, Instant coverageUntil, String status,
                            String resolution, Instant createdAt, Instant updatedAt) {
        static ClaimView from(WarrantyClaim claim) {
            return new ClaimView(claim.getId(), claim.getSaleOrderId(), claim.getSaleOrderLineId(),
                    claim.getPartnerId(), claim.getProductId(), claim.getProductName(), claim.getQuantity(),
                    claim.getIssue(), claim.getCoverageUntil(), claim.getStatus().name(), claim.getResolution(),
                    claim.getCreatedAt(), claim.getUpdatedAt());
        }
    }
}
