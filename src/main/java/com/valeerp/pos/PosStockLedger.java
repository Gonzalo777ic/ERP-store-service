package com.valeerp.pos;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.sales.StockClient;
import com.valeerp.sales.StockClient.StockLine;
import com.valeerp.sales.StockSource;
import com.valeerp.treasury.CashRegister;
import com.valeerp.treasury.CashRegisterService;
import org.springframework.stereotype.Component;

/** Mueve el stock de los tickets POS desde el almacén de la sucursal de su caja. */
@Component
public class PosStockLedger implements StockSource {

    private final StockClient stockClient;
    private final PosConfigRepository configRepository;
    private final PosTicketRepository ticketRepository;
    private final CashRegisterService cashRegisterService;

    public PosStockLedger(StockClient stockClient, PosConfigRepository configRepository,
                          PosTicketRepository ticketRepository, CashRegisterService cashRegisterService) {
        this.stockClient = stockClient;
        this.configRepository = configRepository;
        this.ticketRepository = ticketRepository;
        this.cashRegisterService = cashRegisterService;
    }

    public void issue(PosTicket ticket) {
        PosConfig config = configRepository.findById(ticket.getPosConfigId())
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Config POS no encontrada"));
        CashRegister register = cashRegisterService.require(config.getCashRegisterId());
        if (register.getBranchId() == null) {
            throw new DomainException("Asigne una sucursal a la caja " + register.getName()
                    + " para descontar stock del POS");
        }
        stockClient.issuePos(ticket.getId(), register.getBranchId(), ticket.getCompanyId(),
                "Ticket POS " + ticket.getId(),
                ticket.getLines().stream().map(line -> new StockLine(line.getProductId(), line.getQuantity())).toList());
    }

    public void reverse(PosTicket ticket) {
        stockClient.reversePos(ticket.getId(), ticket.getCompanyId(), "Anulación de ticket POS " + ticket.getId());
    }

    public void restock(PosTicket ticket, PosReturn posReturn) {
        stockClient.restockPos(posReturn.getId(), ticket.getId(), ticket.getCompanyId(),
                "Devolución POS " + posReturn.getId(),
                posReturn.getLines().stream()
                        .map(line -> new StockLine(ticket.requireLine(line.getTicketLineId()).getProductId(),
                                line.getQuantity()))
                        .toList());
    }

    @Override
    public String referenceService() {
        return StockClient.POS;
    }

    @Override
    public boolean isCommitted(Long referenceId) {
        return ticketRepository.findById(referenceId)
                .map(PosTicket::getStatus)
                .filter(status -> status != PosTicketStatus.DRAFT && status != PosTicketStatus.VOIDED)
                .isPresent();
    }
}
