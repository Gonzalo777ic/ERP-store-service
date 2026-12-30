package com.valeerp.treasury;

import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.TimeProvider;
import com.valeerp.store.service.model.CashMovement;
import com.valeerp.store.service.model.CashMovementStatus;
import com.valeerp.store.service.repository.CashMovementRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class BankReconciliationService {

    private final BankStatementRepository repository;
    private final CashMovementRepository movementRepository;
    private final TimeProvider timeProvider;

    public BankReconciliationService(BankStatementRepository repository, CashMovementRepository movementRepository,
                                     TimeProvider timeProvider) {
        this.repository = repository;
        this.movementRepository = movementRepository;
        this.timeProvider = timeProvider;
    }

    public Page<BankStatement> list(Long companyId, Pageable pageable) {
        if (companyId == null) {
            throw new DomainException("La compañía es obligatoria");
        }
        return repository.findByCompanyId(companyId, pageable);
    }

    @Transactional(readOnly = true)
    public BankStatementResponses.Detail detail(Long id) {
        return toDetail(require(id));
    }

    @Transactional
    public BankStatementResponses.Detail importCsv(BankStatementResponses.ImportRequest request) {
        List<BankStatementCsvParser.Row> rows = BankStatementCsvParser.parse(request.content());
        String hash = sha256(request.content());
        if (repository.existsByCompanyIdAndBankAccountIdAndContentHashAndStatusNot(
                request.companyId(), request.bankAccountId(), hash, BankStatementStatus.CANCELLED)) {
            throw new DomainException("Este extracto ya fue importado para la cuenta bancaria");
        }
        String currency = request.currency() == null || request.currency().isBlank()
                ? TreasuryPolicy.baseCurrency() : request.currency();
        BankStatement statement = BankStatement.importRows(request.companyId(), request.bankAccountId(),
                request.fileName(), hash, currency, rows, Actors.current(), timeProvider.now());
        return toDetail(repository.saveAndFlush(statement));
    }

    @Transactional(readOnly = true)
    public List<BankStatementResponses.Movement> candidates(Long statementId, Long lineId) {
        BankStatement statement = require(statementId);
        BankStatementLine line = statement.line(lineId);
        LocalDate day = line.getOperationDate();
        List<CashMovement> matching = movementRepository.findBankMovements(
                        statement.getBankAccountId(), CashChannel.BANK, CashMovementStatus.PROCESSED,
                        statement.getCurrencyCode(),
                        startOf(day.minusDays(TreasuryPolicy.RECONCILIATION_WINDOW_DAYS)),
                        startOf(day.plusDays(TreasuryPolicy.RECONCILIATION_WINDOW_DAYS + 1L)))
                .stream()
                .filter(movement -> line.accepts(movement, statement.getBankAccountId()))
                .toList();
        if (matching.isEmpty()) {
            return List.of();
        }
        Set<Long> taken = new HashSet<>(repository.findMatchedMovementIds(matching.stream().map(CashMovement::getId).toList()));
        return matching.stream()
                .filter(movement -> !taken.contains(movement.getId()))
                .sorted(Comparator.comparingLong(movement -> Math.abs(
                        ChronoUnit.DAYS.between(day, TreasuryPolicy.today(movement.getOccurredAt())))))
                .map(BankStatementResponses.Movement::from)
                .toList();
    }

    @Transactional
    public BankStatementResponses.Detail match(Long statementId, Long lineId, Long movementId) {
        if (movementId == null) {
            throw new DomainException("El movimiento es obligatorio");
        }
        BankStatement statement = lock(statementId);
        CashMovement movement = movementRepository.findForUpdate(movementId)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Movimiento no encontrado"));
        if (!repository.findMatchedMovementIds(List.of(movementId)).isEmpty()) {
            throw new DomainException("El movimiento ya está conciliado con otra línea");
        }
        statement.match(lineId, movement, Actors.current(), timeProvider.now());
        return toDetail(repository.save(statement));
    }

    @Transactional
    public BankStatementResponses.Detail unmatch(Long statementId, Long lineId) {
        BankStatement statement = lock(statementId);
        statement.unmatch(lineId);
        return toDetail(repository.save(statement));
    }

    @Transactional
    public BankStatementResponses.Detail close(Long statementId) {
        BankStatement statement = lock(statementId);
        List<Long> ids = statement.getLines().stream()
                .map(BankStatementLine::getMatchedMovementId)
                .filter(Objects::nonNull)
                .toList();
        if (!ids.isEmpty() && movementRepository.findAllById(ids).stream()
                .anyMatch(movement -> movement.getStatus() != CashMovementStatus.PROCESSED)) {
            throw new DomainException("Hay movimientos conciliados que fueron anulados; deshaz esos emparejamientos");
        }
        statement.close(timeProvider.now());
        return toDetail(repository.save(statement));
    }

    @Transactional
    public BankStatementResponses.Detail reopen(Long statementId) {
        BankStatement statement = lock(statementId);
        statement.reopen();
        return toDetail(repository.save(statement));
    }

    @Transactional
    public BankStatementResponses.Detail cancel(Long statementId) {
        BankStatement statement = lock(statementId);
        statement.cancel(timeProvider.now());
        return toDetail(repository.save(statement));
    }

    private BankStatementResponses.Detail toDetail(BankStatement statement) {
        List<Long> ids = statement.getLines().stream()
                .map(BankStatementLine::getMatchedMovementId)
                .filter(Objects::nonNull)
                .toList();
        Map<Long, CashMovement> movements = ids.isEmpty() ? Map.of() : movementRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(CashMovement::getId, Function.identity()));
        return BankStatementResponses.Detail.from(statement, movements);
    }

    private BankStatement require(Long id) {
        return repository.findById(id).orElseThrow(BankReconciliationService::notFound);
    }

    private BankStatement lock(Long id) {
        return repository.findForUpdate(id).orElseThrow(BankReconciliationService::notFound);
    }

    private static DomainException notFound() {
        return new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Extracto bancario no encontrado");
    }

    private static Instant startOf(LocalDate date) {
        return date.atStartOfDay(ZoneId.systemDefault()).toInstant();
    }

    private static String sha256(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(content.strip().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
