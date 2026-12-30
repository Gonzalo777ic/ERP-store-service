package com.valeerp.sales;

import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.TimeProvider;
import com.valeerp.partner.Partner;
import com.valeerp.partner.PartnerService;
import com.valeerp.sales.SaleApprovalDtos.ApprovalStatus;
import com.valeerp.sales.SaleApprovalDtos.ApprovalView;
import com.valeerp.sales.SaleApprovalDtos.CreditCheck;
import com.valeerp.sales.SaleApprovalDtos.DiscountCheck;
import com.valeerp.sales.SaleApprovalDtos.DiscountLimitView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
public class SaleApprovalService {

    private final SaleOrderRepository saleOrderRepository;
    private final SaleOrderApprovalRepository approvalRepository;
    private final RoleDiscountLimitRepository limitRepository;
    private final PartnerService partnerService;
    private final OutstandingReceivables receivables;
    private final TimeProvider timeProvider;
    private final ApprovalRequestNotifier notifier;

    public SaleApprovalService(SaleOrderRepository saleOrderRepository,
                               SaleOrderApprovalRepository approvalRepository,
                               RoleDiscountLimitRepository limitRepository,
                               PartnerService partnerService,
                               OutstandingReceivables receivables,
                               TimeProvider timeProvider,
                               ApprovalRequestNotifier notifier) {
        this.notifier = notifier;
        this.saleOrderRepository = saleOrderRepository;
        this.approvalRepository = approvalRepository;
        this.limitRepository = limitRepository;
        this.partnerService = partnerService;
        this.receivables = receivables;
        this.timeProvider = timeProvider;
    }

    @Transactional(readOnly = true)
    public ApprovalStatus status(Long orderId) {
        SaleOrder order = requireOrder(orderId);
        List<SaleOrderApproval> approvals = approvalRepository.findBySaleOrderIdOrderByApprovedAtDesc(orderId);
        return new ApprovalStatus(creditCheck(order, approvals), discountCheck(order, approvals),
                SalesAccess.isAdmin(), approvals.stream().map(ApprovalView::from).toList());
    }

    public void assertConfirmable(SaleOrder order) {
        List<SaleOrderApproval> approvals = approvalRepository.findBySaleOrderIdOrderByApprovedAtDesc(order.getId());
        DiscountCheck discount = discountCheck(order, approvals);
        if (discount.exceeded() && !discount.approved()) {
            notifier.notifyRejected(order.getId(), customerName(order), null, discount);
            throw new DomainException("El descuento de " + discount.discountPercent() + "% supera tu máximo de "
                    + discount.maxPercent() + "% y requiere aprobación");
        }
        CreditCheck credit = creditCheck(order, approvals);
        if (credit.exceeded() && !credit.approved()) {
            notifier.notifyRejected(order.getId(), customerName(order), credit, null);
            throw new DomainException("El cliente supera su límite de crédito (" + credit.exposure() + " de "
                    + credit.creditLimit() + " " + credit.currency() + ") y requiere autorización");
        }
    }

    /** Avisa a los aprobadores cuando una cotización guardada excede los límites. */
    public void requestPending(SaleOrder order) {
        if (!order.getStatus().isDraft() || order.isExpired() || !order.total().isPositive()) {
            return;
        }
        Partner partner = partnerService.require(order.getPartnerId());
        List<SaleOrderApproval> approvals = approvalRepository.findBySaleOrderIdOrderByApprovedAtDesc(order.getId());
        Money limit = partner.creditLimit();
        CreditCheck credit = limit == null || !limit.currency().equals(order.getCurrency())
                ? null : creditCheck(order, approvals);
        notifier.request(order.getId(), partner.getName(), credit, discountCheck(order, approvals));
    }

    private String customerName(SaleOrder order) {
        return partnerService.require(order.getPartnerId()).getName();
    }

    @Transactional
    public ApprovalView approve(Long orderId, String rawKind, String reason) {
        SalesAccess.requireAdmin();
        SaleOrder order = requireOrder(orderId);
        if (!order.getStatus().isDraft() || order.isExpired()) {
            throw new DomainException("Solo se autorizan cotizaciones vigentes");
        }
        SaleApprovalKind kind = parseKind(rawKind);
        BigDecimal value;
        if (kind == SaleApprovalKind.CREDIT_LIMIT) {
            CreditCheck credit = creditCheck(order, List.of());
            if (!credit.exceeded()) {
                throw new DomainException("El pedido no supera el límite de crédito");
            }
            value = credit.exposure();
        } else {
            value = SaleOrderMetrics.manualDiscountPercent(order);
            if (value.signum() <= 0) {
                throw new DomainException("El pedido no tiene descuentos manuales");
            }
        }
        SaleOrderApproval approval = SaleOrderApproval.grant(orderId, kind, value, Actors.current(),
                timeProvider.now(), reason);
        return ApprovalView.from(approvalRepository.save(approval));
    }

    @Transactional(readOnly = true)
    public List<DiscountLimitView> limits() {
        return SalesPolicy.SALES_ROLES.stream()
                .map(role -> new DiscountLimitView(role, limitFor(role)))
                .toList();
    }

    @Transactional
    public DiscountLimitView changeLimit(String role, BigDecimal maxPercent) {
        SalesAccess.requireAdmin();
        Instant now = timeProvider.now();
        RoleDiscountLimit limit = limitRepository.findByRole(role)
                .map(existing -> {
                    existing.change(maxPercent, Actors.current(), now);
                    return existing;
                })
                .orElseGet(() -> RoleDiscountLimit.of(role, maxPercent, Actors.current(), now));
        RoleDiscountLimit saved = limitRepository.save(limit);
        return new DiscountLimitView(saved.getRole(), saved.getMaxPercent());
    }

    private CreditCheck creditCheck(SaleOrder order, List<SaleOrderApproval> approvals) {
        Partner partner = partnerService.require(order.getPartnerId());
        Money limit = partner.creditLimit();
        if (limit == null) {
            return new CreditCheck(order.getCurrency(), null, null, null, false, false);
        }
        if (!limit.currency().equals(order.getCurrency())) {
            throw new DomainException("La moneda del pedido no coincide con la del límite de crédito ("
                    + limit.currency() + ")");
        }
        Money outstanding = receivables.outstandingFor(partner.getId(), limit.currency());
        Money exposure = outstanding.plus(order.total());
        boolean exceeded = exposure.greaterThan(limit);
        return new CreditCheck(limit.currency(), limit.amount(), outstanding.amount(), exposure.amount(),
                exceeded, covered(approvals, SaleApprovalKind.CREDIT_LIMIT, exposure.amount()));
    }

    private DiscountCheck discountCheck(SaleOrder order, List<SaleOrderApproval> approvals) {
        BigDecimal percent = SaleOrderMetrics.manualDiscountPercent(order);
        BigDecimal max = SalesAccess.currentRoles().stream()
                .filter(SalesPolicy.SALES_ROLES::contains)
                .map(this::limitFor)
                .max(BigDecimal::compareTo)
                .orElse(SalesPolicy.DEFAULT_MAX_DISCOUNT_PERCENT);
        return new DiscountCheck(percent, max, percent.compareTo(max) > 0,
                covered(approvals, SaleApprovalKind.DISCOUNT, percent));
    }

    private BigDecimal limitFor(String role) {
        return limitRepository.findByRole(role)
                .map(RoleDiscountLimit::getMaxPercent)
                .orElse(SalesPolicy.ADMIN_ROLE.equals(role)
                        ? SalesPolicy.DEFAULT_ADMIN_MAX_DISCOUNT_PERCENT
                        : SalesPolicy.DEFAULT_MAX_DISCOUNT_PERCENT);
    }

    private static boolean covered(List<SaleOrderApproval> approvals, SaleApprovalKind kind, BigDecimal value) {
        return approvals.stream().anyMatch(approval -> approval.getKind() == kind && approval.covers(value));
    }

    private SaleOrder requireOrder(Long id) {
        return saleOrderRepository.findById(id)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Pedido de venta no encontrado"));
    }

    private static SaleApprovalKind parseKind(String raw) {
        try {
            return SaleApprovalKind.valueOf(raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new DomainException("Tipo de autorización no soportado: " + raw);
        }
    }
}
