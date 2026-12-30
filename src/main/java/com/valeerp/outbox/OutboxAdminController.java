package com.valeerp.outbox;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.company.CompanyContext;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/outbox")
@PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_INVENTORY_MANAGER')")
public class OutboxAdminController {

    private static final int PAGE_SIZE = 100;

    private final OutboxRepository repository;
    private final Clock clock;

    public OutboxAdminController(OutboxRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public Overview list(@RequestParam(required = false) OutboxStatus status) {
        PageRequest page = PageRequest.of(0, PAGE_SIZE);
        Long companyId = CompanyContext.current();
        List<OutboxMessage> messages = status == null
                ? repository.findByCompanyIdOrderByIdDesc(companyId, page)
                : repository.findByCompanyIdAndStatusOrderByIdDesc(companyId, status, page);
        return new Overview(
                repository.countByCompanyIdAndStatus(companyId, OutboxStatus.PENDING),
                repository.countByCompanyIdAndStatus(companyId, OutboxStatus.DELIVERED),
                repository.countByCompanyIdAndStatus(companyId, OutboxStatus.FAILED),
                messages.stream().map(MessageView::from).toList());
    }

    @RequiresPermission(WritePermission.ACCOUNTING_OUTBOX_WRITE)
    @PostMapping("/{id}/retry")
    @Transactional
    public MessageView retry(@PathVariable Long id) {
        OutboxMessage message = repository.findForUpdate(id)
                .filter(found -> CompanyContext.current().equals(found.getCompanyId()))
                .orElseThrow(() -> new DomainException("Evento no encontrado"));
        message.retry(clock.instant());
        return MessageView.from(repository.save(message));
    }

    public record Overview(long pending, long delivered, long failed, List<MessageView> messages) {
    }

    public record MessageView(Long id, String eventId, String eventType, String aggregateKey, OutboxStatus status,
                              int attempts, Instant nextAttemptAt, String lastError, Instant createdAt,
                              Instant deliveredAt, String payload, Long companyId) {
        static MessageView from(OutboxMessage m) {
            return new MessageView(m.getId(), m.getEventId(), m.getEventType(), m.getAggregateKey(), m.getStatus(),
                    m.getAttempts(), m.getNextAttemptAt(), m.getLastError(), m.getCreatedAt(), m.getDeliveredAt(),
                    m.getPayload(), m.getCompanyId());
        }
    }
}
