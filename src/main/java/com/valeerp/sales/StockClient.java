package com.valeerp.sales;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.outbox.IntegrationEvents;
import com.valeerp.outbox.OutboxPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

/**
 * Reserva stock de forma síncrona y encola el movimiento real en el outbox transaccional.
 */
@Component
public class StockClient {

    public static final String SALES = IntegrationEvents.SOURCE_SALES;
    public static final String POS = IntegrationEvents.SOURCE_POS;
    private static final String RETURNS = "RETURNS";
    private static final String POS_RETURNS = "POS_RETURNS";
    private static final String SALE_ISSUE_TYPE = "SALIDA_VENTA";
    private static final String RETURN_TYPE = "AJUSTE_DEVOLUCION";

    private final OutboxPublisher outbox;
    private final StockReservationClient reservations;

    public StockClient(OutboxPublisher outbox, StockReservationClient reservations) {
        this.outbox = outbox;
        this.reservations = reservations;
    }

    public void issue(Long referenceId, String reason, List<StockLine> lines) {
        issue(referenceId, null, reason, lines);
    }

    /** Reserva en la sucursal indicada; sin sucursal se usa el almacén principal. */
    public void issue(Long referenceId, Long branchId, String reason, List<StockLine> lines) {
        issueReserved(SALES, referenceId, branchId, CompanyContext.current(), reason, lines);
    }

    public void issuePos(Long ticketId, Long branchId, Long companyId, String reason, List<StockLine> lines) {
        issueReserved(POS, ticketId, branchId, companyId, reason, lines);
    }

    public void restock(Long referenceId, Long saleId, String reason, List<StockLine> lines) {
        enqueue(IntegrationEvents.STOCK_RESTOCK, key(SALES, saleId),
                new StockCommand(referenceId, RETURNS, reason, RETURN_TYPE, lines, saleId, CompanyContext.current()));
    }

    public void restockPos(Long returnId, Long ticketId, Long companyId, String reason, List<StockLine> lines) {
        enqueue(IntegrationEvents.STOCK_RESTOCK, key(POS, ticketId),
                new StockCommand(returnId, POS_RETURNS, reason, RETURN_TYPE, lines, ticketId, companyId));
    }

    public void reverse(Long referenceId, String referenceService, String reason) {
        reverseReserved(referenceService, referenceId, CompanyContext.current(), reason);
    }

    public void reversePos(Long ticketId, Long companyId, String reason) {
        reverseReserved(POS, ticketId, companyId, reason);
    }

    private void issueReserved(String service, Long referenceId, Long branchId, Long companyId, String reason,
                               List<StockLine> lines) {
        try {
            reservations.reserve(service, referenceId, branchId, lines);
        } catch (DomainException ex) {
            if (StockReservationClient.UNAVAILABLE_CODE.equals(ex.code())) {
                reservations.releaseQuietly(service, referenceId);
            }
            throw ex;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                CompanyContext.run(companyId, () -> {
                    if (status == STATUS_COMMITTED) {
                        reservations.confirmQuietly(service, referenceId);
                    } else if (status == STATUS_ROLLED_BACK) {
                        reservations.releaseQuietly(service, referenceId);
                    }
                });
            }
        });
        enqueue(IntegrationEvents.STOCK_ISSUE, key(service, referenceId),
                new StockCommand(referenceId, service, reason, SALE_ISSUE_TYPE, lines, null, companyId));
    }

    private void reverseReserved(String service, Long referenceId, Long companyId, String reason) {
        enqueue(IntegrationEvents.STOCK_REVERSE, key(service, referenceId),
                new StockCommand(referenceId, service, reason, null, List.of(), null, companyId));
        if (SALES.equals(service) || POS.equals(service)) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    CompanyContext.run(companyId, () -> reservations.releaseQuietly(service, referenceId));
                }
            });
        }
    }

    private void enqueue(String type, String key, StockCommand command) {
        outbox.publish(type, key, command);
    }

    private static String key(String service, Long referenceId) {
        return service + "-" + referenceId;
    }

    public record StockLine(Long productId, int quantity, Long warehouseId) {
        public StockLine(Long productId, int quantity) {
            this(productId, quantity, null);
        }

    }

    public record StockCommand(Long referenceId, String referenceService, String reason, String type,
                               List<StockLine> lines, Long sourceReferenceId, Long companyId) {
    }
}
