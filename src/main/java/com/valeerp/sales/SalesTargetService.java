package com.valeerp.sales;

import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.TimeProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
public class SalesTargetService {

    private final SalesTargetRepository targetRepository;
    private final SaleOrderRepository saleOrderRepository;
    private final TimeProvider timeProvider;

    public SalesTargetService(SalesTargetRepository targetRepository,
                              SaleOrderRepository saleOrderRepository,
                              TimeProvider timeProvider) {
        this.targetRepository = targetRepository;
        this.saleOrderRepository = saleOrderRepository;
        this.timeProvider = timeProvider;
    }

    @Transactional(readOnly = true)
    public List<TargetView> list() {
        return targetRepository.findByDeletedAtIsNullOrderByPeriodStartDesc().stream().map(this::view).toList();
    }

    @Transactional
    public TargetView create(TargetRequest request) {
        SalesAccess.requireAdmin();
        SalesTarget target = SalesTarget.define(request.sellerId(), request.periodStart(), request.periodEnd(),
                amount(request));
        ensureNoOverlap(target, null);
        return view(targetRepository.save(target));
    }

    @Transactional
    public TargetView update(Long id, TargetRequest request) {
        SalesAccess.requireAdmin();
        SalesTarget target = require(id);
        target.change(request.sellerId(), request.periodStart(), request.periodEnd(), amount(request));
        ensureNoOverlap(target, id);
        return view(targetRepository.save(target));
    }

    @Transactional
    public void retire(Long id) {
        SalesAccess.requireAdmin();
        SalesTarget target = require(id);
        target.retire(Actors.currentActor(), timeProvider.now());
        targetRepository.save(target);
    }

    private TargetView view(SalesTarget target) {
        Money goal = target.target();
        Instant from = target.getPeriodStart().atStartOfDay(SalesPolicy.BUSINESS_ZONE).toInstant();
        Instant to = target.getPeriodEnd().plusDays(1).atStartOfDay(SalesPolicy.BUSINESS_ZONE).toInstant();
        Money achieved = Money.zero(goal.currency());
        int orders = 0;
        for (SaleOrder order : saleOrderRepository
                .findBySellerIdAndStatusAndConfirmedAtGreaterThanEqualAndConfirmedAtLessThan(
                        target.getSellerId(), SaleOrderStatus.CONFIRMED, from, to)) {
            if (goal.currency().equals(order.getCurrency())) {
                achieved = achieved.plus(order.base());
                orders++;
            }
        }
        return new TargetView(target.getId(), target.getSellerId(), target.getPeriodStart(), target.getPeriodEnd(),
                goal.currency(), goal.amount(), achieved.amount(), orders,
                SaleOrderMetrics.percentOf(achieved, goal.amount()),
                target.getCreatedAt(), target.getCreatedBy(), target.getUpdatedAt(), target.getUpdatedBy());
    }

    private void ensureNoOverlap(SalesTarget target, Long excludeId) {
        boolean overlap = targetRepository
                .findBySellerIdAndDeletedAtIsNullAndPeriodStartLessThanEqualAndPeriodEndGreaterThanEqual(
                        target.getSellerId(), target.getPeriodEnd(), target.getPeriodStart())
                .stream()
                .anyMatch(other -> !other.getId().equals(excludeId));
        if (overlap) {
            throw new DomainException("El vendedor ya tiene una meta en ese periodo");
        }
    }

    private static Money amount(TargetRequest request) {
        return Money.of(request.targetAmount(), SalesPolicy.DEFAULT_CURRENCY.code());
    }

    private SalesTarget require(Long id) {
        return targetRepository.findById(id)
                .filter(target -> !target.isRetired())
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Meta no encontrada"));
    }

    public record TargetRequest(Long sellerId, LocalDate periodStart, LocalDate periodEnd, BigDecimal targetAmount) {
    }

    public record TargetView(Long id, Long sellerId, LocalDate periodStart, LocalDate periodEnd, String currency,
                             BigDecimal targetAmount, BigDecimal achievedAmount, int orderCount,
                             BigDecimal progressPercent,
                             java.time.Instant createdAt, String createdBy, java.time.Instant updatedAt, String updatedBy) {
    }
}
