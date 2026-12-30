package com.valeerp.pos;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.TimeProvider;
import com.valeerp.pos.PosPricingClient.PricedProduct;
import com.valeerp.store.service.model.TaxRate;
import com.valeerp.treasury.PaymentMethodService;
import com.valeerp.store.service.repository.TaxRateRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class PosTicketService {

    private final PosTicketRepository ticketRepository;
    private final PosConfigRepository configRepository;
    private final PosReversalDocumentRepository reversalRepository;
    private final TaxRateRepository taxRateRepository;
    private final PaymentMethodService paymentMethodService;
    private final TimeProvider timeProvider;
    private final PosPricingClient pricingClient;
    private final PosCashLedger cashLedger;
    private final PosAccountingEvents accounting;
    private final PosStockLedger stock;

    public PosTicketService(PosTicketRepository ticketRepository,
                            PosConfigRepository configRepository,
                            PosReversalDocumentRepository reversalRepository,
                            TaxRateRepository taxRateRepository,
                            PaymentMethodService paymentMethodService,
                            TimeProvider timeProvider,
                            PosPricingClient pricingClient,
                            PosCashLedger cashLedger,
                            PosAccountingEvents accounting,
                            PosStockLedger stock) {
        this.stock = stock;
        this.accounting = accounting;
        this.ticketRepository = ticketRepository;
        this.configRepository = configRepository;
        this.reversalRepository = reversalRepository;
        this.taxRateRepository = taxRateRepository;
        this.paymentMethodService = paymentMethodService;
        this.timeProvider = timeProvider;
        this.pricingClient = pricingClient;
        this.cashLedger = cashLedger;
    }

    public Page<PosTicket> list(Long companyId, Long posConfigId, PosTicketStatus status, Pageable pageable) {
        if (posConfigId != null && status != null) {
            return ticketRepository.findByPosConfigIdAndStatus(posConfigId, status, pageable);
        }
        if (posConfigId != null) {
            return ticketRepository.findByPosConfigId(posConfigId, pageable);
        }
        if (companyId != null) {
            return ticketRepository.findByCompanyId(companyId, pageable);
        }
        if (status != null) {
            return ticketRepository.findByStatus(status, pageable);
        }
        return ticketRepository.findAll(pageable);
    }

    public PosTicket require(Long id) {
        return ticketRepository.findById(id)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Ticket POS no encontrado"));
    }

    public List<PosReversalDocument> reversalsOf(Long ticketId) {
        return reversalRepository.findByTicketIdOrderByCreatedAtAsc(ticketId);
    }

    @Transactional(readOnly = true)
    public List<PricedProduct> prices(Long posConfigId, List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return List.of();
        }
        return List.copyOf(pricingClient.quote(requireConfig(posConfigId), productIds, null).values());
    }

    @Transactional
    public PosTicket open(PosTicketOpenRequest request) {
        PosConfig config = requireConfig(request.posConfigId());
        Long sessionId = cashLedger.resolveSessionId(config, request.cashSessionId());
        PosTicket ticket = PosTicket.open(config, sessionId, request.partnerId(), timeProvider.now());
        return ticketRepository.save(ticket);
    }

    /** Calcula totales con el agregado sin persistir el ticket. */
    @Transactional(readOnly = true)
    public PosTicket preview(PosTicketPreviewRequest request) {
        PosConfig config = requireConfig(request.posConfigId());
        PosTicket ticket = PosTicket.open(config, null, null, timeProvider.now());
        appendLines(config, ticket, request.lines());
        return ticket;
    }

    @Transactional
    public PosTicket checkout(PosTicketCheckoutRequest request) {
        PosConfig config = requireConfig(request.posConfigId());
        Long sessionId = cashLedger.resolveSessionId(config, request.cashSessionId());
        PosTicket ticket = PosTicket.open(config, sessionId, request.partnerId(), timeProvider.now());
        appendLines(config, ticket, request.lines());
        if (request.payments() != null) {
            for (PosTicketAddPaymentRequest payment : request.payments()) {
                appendPayment(ticket, payment);
            }
        }
        ticket.post(timeProvider.now());
        PosTicket saved = ticketRepository.save(ticket);
        cashLedger.recordSale(saved);
        accounting.posted(saved);
        stock.issue(saved);
        return saved;
    }

    @Transactional
    public PosTicket addLine(Long ticketId, PosTicketAddLineRequest request) {
        PosTicket ticket = require(ticketId);
        PosConfig config = requireConfig(ticket.getPosConfigId());
        appendLines(config, ticket, List.of(
                new PosTicketPreviewRequest.Line(request.productId(), request.quantity(), request.taxRateId())));
        return ticketRepository.save(ticket);
    }

    @Transactional
    public PosTicket addPayment(Long ticketId, PosTicketAddPaymentRequest request) {
        PosTicket ticket = require(ticketId);
        appendPayment(ticket, request);
        return ticketRepository.save(ticket);
    }

    @Transactional
    public PosTicket post(Long ticketId) {
        PosTicket ticket = require(ticketId);
        ticket.post(timeProvider.now());
        PosTicket saved = ticketRepository.save(ticket);
        cashLedger.recordSale(saved);
        accounting.posted(saved);
        stock.issue(saved);
        return saved;
    }

    @Transactional
    public PosTicket voidTicket(Long ticketId, PosTicketVoidRequest request) {
        PosTicket ticket = require(ticketId);
        ticket.markVoided(request.reason(), timeProvider.now());
        PosReversalDocument reversal = PosReversalDocument.voidOf(ticket, request.reason(), timeProvider.now());
        reversalRepository.save(reversal);
        cashLedger.reverseSale(ticket, request.reason());
        accounting.voided(ticket);
        stock.reverse(ticket);
        return ticketRepository.save(ticket);
    }

    private PosConfig requireConfig(Long posConfigId) {
        if (posConfigId == null) {
            throw new DomainException("La config POS es obligatoria");
        }
        return configRepository.findById(posConfigId)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Config POS no encontrada"));
    }

    private void appendLines(PosConfig config, PosTicket ticket, List<PosTicketPreviewRequest.Line> lines) {
        if (lines == null || lines.isEmpty()) {
            throw new DomainException("El ticket no tiene líneas");
        }
        for (PosTicketPreviewRequest.Line line : lines) {
            if (line.productId() == null) {
                throw new DomainException("productId es obligatorio");
            }
            if (line.taxRateId() == null) {
                throw new DomainException("taxRateId es obligatorio");
            }
        }
        Map<Long, PricedProduct> products = pricingClient.quote(
                config,
                lines.stream().map(PosTicketPreviewRequest.Line::productId).distinct().toList(),
                ticket.getPartnerId());
        for (PosTicketPreviewRequest.Line line : lines) {
            TaxRate taxRate = taxRateRepository.findById(line.taxRateId())
                    .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Tasa de impuesto no encontrada"));
            if (taxRate.isRetired()) {
                throw new DomainException("La tasa de impuesto está dada de baja");
            }
            PricedProduct product = products.get(line.productId());
            Money unitPrice = pricingClient.requirePrice(config, product);
            ticket.addLine(line.productId(), product.name(), line.quantity(), unitPrice,
                    taxRate.getId(), taxRate.getRate());
        }
    }

    private void appendPayment(PosTicket ticket, PosTicketAddPaymentRequest request) {
        if (request.paymentMethodId() == null) {
            throw new DomainException("paymentMethodId es obligatorio");
        }
        ticket.addPayment(paymentMethodService.require(request.paymentMethodId()).getId(),
                Money.of(request.amount(), ticket.getCurrency()));
    }
}
