package com.valeerp.treasury.ledger;

import com.valeerp.treasury.MoneyDto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class AdvanceDtos {

    private AdvanceDtos() {
    }

    public record CreateRequest(Long companyId, CounterpartySide side, Long counterpartyId, LocalDate advanceDate,
                                BigDecimal amount, String currency, Long paymentMethodId, Long bankAccountId,
                                Long cashSessionId, String reference, String concept) {
    }

    public record ApplyRequest(Long documentId, BigDecimal amount) {
    }

    public record Application(Long id, Long documentId, String documentNumber, LocalDate appliedOn, MoneyDto amount) {
    }

    public record Response(Long id, String number, Long companyId, String side, Long counterpartyId,
                           String counterpartyName, LocalDate advanceDate, MoneyDto amount, MoneyDto applied,
                           MoneyDto available, Long paymentMethodId, Long bankAccountId, Long cashSessionId,
                           String reference, String concept, String status, List<Application> applications) {

        static Response from(Advance a, String counterpartyName) {
            return new Response(a.getId(), a.number(), a.getCompanyId(), a.getSide().name(), a.getCounterpartyId(),
                    counterpartyName, a.getAdvanceDate(), MoneyDto.from(a.money()), MoneyDto.from(a.applied()),
                    MoneyDto.from(a.available()), a.getPaymentMethodId(), a.getBankAccountId(), a.getCashSessionId(),
                    a.getReference(), a.getConcept(), a.getStatus().name(),
                    a.getApplications().stream()
                            .map(x -> new Application(x.getId(), x.getDocumentId(), x.getDocumentNumber(),
                                    x.getAppliedOn(), MoneyDto.from(x.money())))
                            .toList());
        }
    }

    public record Target(Long documentId, String documentNumber, LocalDate issueDate, LocalDate dueDate,
                         MoneyDto balance, MoneyDto suggested) {
    }
}
