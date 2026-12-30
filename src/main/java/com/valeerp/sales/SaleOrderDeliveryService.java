package com.valeerp.sales;

import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.TimeProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class SaleOrderDeliveryService {

    private final SaleOrderRepository saleOrderRepository;
    private final SaleOrderDeliveryRepository deliveryRepository;
    private final TimeProvider timeProvider;

    public SaleOrderDeliveryService(SaleOrderRepository saleOrderRepository,
                                    SaleOrderDeliveryRepository deliveryRepository,
                                    TimeProvider timeProvider) {
        this.saleOrderRepository = saleOrderRepository;
        this.deliveryRepository = deliveryRepository;
        this.timeProvider = timeProvider;
    }

    @Transactional(readOnly = true)
    public List<DeliveryView> list(Long orderId) {
        return deliveryRepository.findBySaleOrderIdOrderByDeliveredAtDesc(orderId).stream()
                .map(DeliveryView::from)
                .toList();
    }

    @Transactional
    public DeliveryView deliver(Long orderId, DeliveryRequest request) {
        if (request == null || request.lines() == null || request.lines().isEmpty()) {
            throw new DomainException("La entrega exige al menos una línea");
        }
        SaleOrder order = saleOrderRepository.findLockedById(orderId)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Pedido de venta no encontrado"));
        List<SaleOrderDelivery.Line> delivered = new ArrayList<>();
        for (DeliveryLineRequest line : request.lines()) {
            int quantity = line.quantity() == null ? 0 : line.quantity();
            order.deliver(line.lineId(), quantity);
            SaleOrderLine source = order.requireLine(line.lineId());
            delivered.add(new SaleOrderDelivery.Line(source.getId(), source.getProductName(), quantity));
        }
        saleOrderRepository.save(order);
        return DeliveryView.from(deliveryRepository.save(SaleOrderDelivery.record(
                orderId, timeProvider.now(), Actors.current(), request.notes(), delivered)));
    }

    public record DeliveryRequest(String notes, List<DeliveryLineRequest> lines) {
    }

    public record DeliveryLineRequest(Long lineId, Integer quantity) {
    }

    public record DeliveryLineView(Long lineId, String productName, int quantity) {
    }

    public record DeliveryView(Long id, Instant deliveredAt, String deliveredBy, String notes,
                               List<DeliveryLineView> lines) {
        static DeliveryView from(SaleOrderDelivery delivery) {
            return new DeliveryView(delivery.getId(), delivery.getDeliveredAt(), delivery.getDeliveredBy(),
                    delivery.getNotes(),
                    delivery.getLines().stream()
                            .map(line -> new DeliveryLineView(line.getSaleOrderLineId(), line.getProductName(),
                                    line.getQuantity()))
                            .toList());
        }
    }
}
