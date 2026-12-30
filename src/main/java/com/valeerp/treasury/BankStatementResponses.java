package com.valeerp.treasury;

import com.valeerp.kernel.Money;
import com.valeerp.store.service.model.CashMovement;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class BankStatementResponses {

    private BankStatementResponses() {
    }

    public record Settings(String template, int maxLines, int windowDays, String defaultCurrency) {
    }

    public record ImportRequest(Long companyId, Long bankAccountId, String fileName, String currency, String content) {
    }

    public record MatchRequest(Long movementId) {
    }

    public record Summary(Long id, Long companyId, Long bankAccountId, String fileName, String currency,
                          String status, LocalDate periodStart, LocalDate periodEnd, int lineCount,
                          int matchedCount, Instant importedAt) {
        static Summary from(BankStatement s) {
            return new Summary(s.getId(), s.getCompanyId(), s.getBankAccountId(), s.getFileName(), s.getCurrencyCode(),
                    s.getStatus().name(), s.getPeriodStart(), s.getPeriodEnd(), s.getLineCount(),
                    s.getMatchedCount(), s.getImportedAt());
        }
    }

    public record Movement(Long id, LocalDate date, String type, String concept, String reference,
                           MoneyDto amount, String status) {
        static Movement from(CashMovement m) {
            return new Movement(m.getId(), TreasuryPolicy.today(m.getOccurredAt()), m.getType().name(),
                    m.getConcept(), m.getExternalReference(), MoneyDto.from(m.signedEffectOnCash()),
                    m.getStatus().name());
        }
    }

    public record Line(Long id, int lineNumber, LocalDate date, String description, String reference,
                       MoneyDto amount, Movement movement) {
    }

    public record Detail(Summary statement, MoneyDto total, MoneyDto matchedTotal, MoneyDto pendingTotal,
                         List<Line> lines) {
        static Detail from(BankStatement s, Map<Long, CashMovement> movements) {
            Money total = s.total();
            Money matched = s.matchedTotal();
            List<Line> lines = s.getLines().stream().map(line -> {
                CashMovement movement = line.isMatched() ? movements.get(line.getMatchedMovementId()) : null;
                return new Line(line.getId(), line.getLineNumber(), line.getOperationDate(), line.getDescription(),
                        line.getReference(), MoneyDto.from(line.money()),
                        movement == null ? null : Movement.from(movement));
            }).toList();
            return new Detail(Summary.from(s), MoneyDto.from(total), MoneyDto.from(matched),
                    MoneyDto.from(total.minus(matched)), lines);
        }
    }
}
