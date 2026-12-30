package com.valeerp.treasury;

import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.TimeProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PaymentMethodService {

    private final PaymentMethodRepository repository;
    private final TimeProvider timeProvider;

    public PaymentMethodService(PaymentMethodRepository repository, TimeProvider timeProvider) {
        this.repository = repository;
        this.timeProvider = timeProvider;
    }

    public List<PaymentMethod> list() {
        return repository.findByDeletedAtIsNullOrderByNameAsc();
    }

    public PaymentMethod require(Long id) {
        if (id == null) {
            throw new DomainException("El método de pago es obligatorio");
        }
        return repository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new DomainException(
                        DomainExceptionHandler.NOT_FOUND_CODE, "Método de pago no encontrado"));
    }

    /** Lectura histórica: incluye métodos dados de baja. */
    public PaymentMethod requireHistorical(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new DomainException(
                        DomainExceptionHandler.NOT_FOUND_CODE, "Método de pago no encontrado"));
    }

    @Transactional
    public PaymentMethod create(PaymentMethodCreateRequest request) {
        String code = resolveCode(request.code(), request.name());
        if (repository.existsByCodeAndDeletedAtIsNull(code)) {
            throw new DomainException("Ya existe un método de pago con código " + code);
        }
        PaymentMethodKind kind = PaymentMethodKind.require(request.kind());
        boolean requiresReference = Boolean.TRUE.equals(request.requiresReference());
        return repository.save(PaymentMethod.create(code, request.name(), kind, requiresReference));
    }

    @Transactional
    public PaymentMethod update(Long id, PaymentMethodUpdateRequest request) {
        PaymentMethod method = require(id);
        String code = request.code() == null || request.code().isBlank()
                ? method.getCode()
                : PaymentMethod.normalizeCode(request.code());
        repository.findByCodeAndDeletedAtIsNull(code)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new DomainException("Ya existe un método de pago con código " + code);
                });
        method.rename(
                code,
                request.name(),
                PaymentMethodKind.require(request.kind()),
                request.requiresReference() == null ? method.isRequiresReference() : request.requiresReference()
        );
        return repository.save(method);
    }

    @Transactional
    public void retire(Long id) {
        PaymentMethod method = require(id);
        method.archive(Actors.currentActor(), timeProvider.now());
        repository.save(method);
    }

    private static String resolveCode(String code, String name) {
        return code == null || code.isBlank() ? PaymentMethod.codeFromName(name) : PaymentMethod.normalizeCode(code);
    }
}
