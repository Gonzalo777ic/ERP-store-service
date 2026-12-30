package com.valeerp.demo;

import com.valeerp.demo.DemoInventoryClient.Inventory;
import com.valeerp.demo.DemoInventoryClient.Position;
import com.valeerp.demo.DemoPrerequisites.Setup;
import com.valeerp.demo.DemoScenarioData.Sale;
import com.valeerp.dispatch.DispatchGuide;
import com.valeerp.dispatch.DispatchGuideRepository;
import com.valeerp.dispatch.DispatchGuideRequests.CreateDispatchGuideRequest;
import com.valeerp.dispatch.DispatchGuideRequests.LineRequest;
import com.valeerp.dispatch.DispatchGuideService;
import com.valeerp.dispatch.TransferReason;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.TimeProvider;
import com.valeerp.sales.InvoicingPolicy;
import com.valeerp.sales.SaleOrder;
import com.valeerp.sales.SaleOrderCreateRequest;
import com.valeerp.sales.SaleOrderDeliveryService;
import com.valeerp.sales.SaleOrderDeliveryService.DeliveryLineRequest;
import com.valeerp.sales.SaleOrderDeliveryService.DeliveryRequest;
import com.valeerp.sales.SaleOrderLineRequest;
import com.valeerp.sales.SaleOrderRepository;
import com.valeerp.sales.SaleOrderService;
import com.valeerp.sales.SaleOrderStatus;
import com.valeerp.sales.SalesPolicy;
import com.valeerp.store.service.repository.CollectionRepository;
import com.valeerp.treasury.legacy.CollectionService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Pedido, confirmación, despacho y cobro de cada venta de demostración. */
@Component
@ConditionalOnProperty(name = CommercialDemoSeeder.ENABLED, havingValue = "true")
class DemoSales {

    private final SaleOrderService orders;
    private final SaleOrderRepository orderRepository;
    private final SaleOrderDeliveryService deliveries;
    private final DispatchGuideService guides;
    private final DispatchGuideRepository guideRepository;
    private final CollectionService collections;
    private final CollectionRepository collectionRepository;
    private final TimeProvider timeProvider;

    DemoSales(SaleOrderService orders, SaleOrderRepository orderRepository, SaleOrderDeliveryService deliveries,
              DispatchGuideService guides, DispatchGuideRepository guideRepository, CollectionService collections,
              CollectionRepository collectionRepository, TimeProvider timeProvider) {
        this.orders = orders;
        this.orderRepository = orderRepository;
        this.deliveries = deliveries;
        this.guides = guides;
        this.guideRepository = guideRepository;
        this.collections = collections;
        this.collectionRepository = collectionRepository;
        this.timeProvider = timeProvider;
    }

    /** Completa los pasos pendientes de una venta y devuelve lo emitido. */
    @Transactional
    public Issued complete(Sale sale, Long partnerId, Long sellerId, Setup setup, Inventory inventory) {
        SaleOrder order = existing(sale).orElseGet(() -> quote(sale, partnerId, sellerId, setup, inventory));
        if (order.getStatus().isDraft()) {
            order = orders.confirm(order.getId());
        }
        if (order.getStatus() != SaleOrderStatus.CONFIRMED || order.getSaleId() == null) {
            throw new DomainException("El pedido " + sale.reference() + " no tiene una venta emitida");
        }
        dispatch(sale, order, inventory);
        Long collectionId = sale.collects() ? collect(sale, order, setup) : null;
        return new Issued(order.getSaleId(), collectionId);
    }

    /** Ventas ya completadas, para no volver a consultar inventario en arranques posteriores. */
    @Transactional(readOnly = true)
    public Optional<Issued> completed(Sale sale) {
        Optional<SaleOrder> found = existing(sale);
        if (found.isEmpty() || found.get().getSaleId() == null) {
            return Optional.empty();
        }
        SaleOrder order = found.get();
        boolean delivered = order.getLines().stream().allMatch(line -> line.getPendingQuantity() == 0);
        boolean guided = guideRepository.findBySaleOrderIdOrderByIdAsc(order.getId()).stream()
                .anyMatch(guide -> !guide.getStatus().isDraft());
        if (!delivered || !guided) {
            return Optional.empty();
        }
        if (!sale.collects()) {
            return Optional.of(new Issued(order.getSaleId(), null));
        }
        return collectionOf(sale, order.getSaleId()).map(id -> new Issued(order.getSaleId(), id));
    }

    private Optional<SaleOrder> existing(Sale sale) {
        return orderRepository.findByNotesOrderByIdAsc(sale.reference()).stream().findFirst();
    }

    private SaleOrder quote(Sale sale, Long partnerId, Long sellerId, Setup setup, Inventory inventory) {
        List<SaleOrderLineRequest> lines = sale.lines().stream().map(line -> {
            Position product = inventory.product(line.sku());
            if (product.availableQty() < line.quantity()) {
                throw new DomainException("Stock insuficiente de " + line.sku() + " en "
                        + DemoScenarioData.WAREHOUSE_CODE);
            }
            return new SaleOrderLineRequest(product.productId(), null, line.quantity(), null, null, null,
                    null, null, setup.taxRateId());
        }).toList();
        SaleOrderCreateRequest header = new SaleOrderCreateRequest(partnerId, null,
                SalesPolicy.DEFAULT_CURRENCY.code(), null, InvoicingPolicy.ORDERED.name(), sale.reference(),
                inventory.branchId(), inventory.warehouseId());
        SaleOrder order = orders.createWithLines(header, sellerId, lines);
        orderRepository.flush();
        return order;
    }

    private void dispatch(Sale sale, SaleOrder order, Inventory inventory) {
        List<DispatchGuide> existing = guideRepository.findBySaleOrderIdOrderByIdAsc(order.getId());
        if (existing.isEmpty()) {
            List<LineRequest> lines = order.getLines().stream()
                    .map(line -> new LineRequest(line.getProductId(), line.getProductName(), line.getQuantity()))
                    .toList();
            Long guideId = guides.create(new CreateDispatchGuideRequest(DemoScenarioData.SENDER_NAME,
                    sale.customer().name(), sale.customer().document(), TransferReason.SALE.name(),
                    inventory.branchAddress(), sale.customer().address(), order.getSaleId(), order.getId(),
                    sale.reference(), lines)).id();
            guides.issue(guideId);
        } else if (existing.get(0).getStatus().isDraft()) {
            guides.issue(existing.get(0).getId());
        }
        List<DeliveryLineRequest> pending = order.getLines().stream()
                .filter(line -> line.getPendingQuantity() > 0)
                .map(line -> new DeliveryLineRequest(line.getId(), line.getPendingQuantity()))
                .toList();
        if (!pending.isEmpty()) {
            deliveries.deliver(order.getId(), new DeliveryRequest(sale.reference(), pending));
        }
    }

    private Long collect(Sale sale, SaleOrder order, Setup setup) {
        Optional<Long> existing = collectionOf(sale, order.getSaleId());
        if (existing.isPresent()) {
            return existing.get();
        }
        Money amount = order.total().times(sale.collectedShare());
        LocalDateTime now = LocalDateTime.ofInstant(timeProvider.now(), SalesPolicy.BUSINESS_ZONE);
        return collections.register(order.getSaleId(), amount.amount(),
                setup.paymentMethods().get(sale.method().code()), sale.reference(), now).getId();
    }

    private Optional<Long> collectionOf(Sale sale, Long saleId) {
        return collectionRepository.findBySaleId(saleId).stream()
                .filter(collection -> sale.reference().equals(collection.getReferenceNumber()))
                .map(collection -> collection.getId())
                .findFirst();
    }

    record Issued(Long saleId, Long collectionId) {
    }
}
