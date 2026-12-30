package com.valeerp.kernel.company;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.error.ApiProblemException;
import com.valeerp.kernel.error.ErrorCode;

import java.util.function.Supplier;

/** Compañía activa del hilo en curso. Sin contexto explícito rige la compañía por defecto. */
public final class CompanyContext {

    public static final String HEADER = "X-Company-Id";
    public static final String FILTER = "activeCompany";
    public static final String FILTER_PARAM = "activeCompanyId";
    public static final String COLUMN = "company_id";
    public static final String FILTER_CONDITION = COLUMN + " = :" + FILTER_PARAM;

    private static final ThreadLocal<Long> CURRENT = new ThreadLocal<>();
    private static volatile Long defaultCompanyId;
    private static volatile Supplier<Long> defaultResolver;

    private CompanyContext() {
    }

    static void configureDefault(Long companyId) {
        defaultCompanyId = require(companyId);
    }

    static void useResolver(Supplier<Long> resolver) {
        defaultResolver = resolver;
    }

    static boolean hasDefault() {
        return defaultCompanyId != null;
    }

    public static Long defaultCompany() {
        if (defaultCompanyId == null && defaultResolver != null) {
            return defaultResolver.get();
        }
        if (defaultCompanyId == null) {
            throw new IllegalStateException("La compañía por defecto no está configurada");
        }
        return defaultCompanyId;
    }

    public static Long current() {
        Long companyId = CURRENT.get();
        return companyId == null ? defaultCompany() : companyId;
    }

    public static boolean isBound() {
        return CURRENT.get() != null;
    }

    public static void bind(Long companyId) {
        CURRENT.set(require(companyId));
    }

    public static void clear() {
        CURRENT.remove();
    }

    public static <T> T within(Long companyId, Supplier<T> action) {
        Long previous = CURRENT.get();
        bind(companyId);
        try {
            return action.get();
        } finally {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        }
    }

    public static void run(Long companyId, Runnable action) {
        within(companyId, () -> {
            action.run();
            return null;
        });
    }

    /** Rechaza una compañía distinta de la activa cuando hay un contexto enlazado. */
    public static void ensureActive(Long companyId) {
        Long active = CURRENT.get();
        if (active != null && companyId != null && !companyId.equals(active)) {
            throw new ApiProblemException(ErrorCode.ACCESS_DENIED,
                    "La compañía indicada no coincide con la compañía activa");
        }
    }

    /** Asigna la compañía activa a un registro nuevo y rechaza uno de otra compañía. */
    public static Long stamp(Long existing) {
        if (existing == null) {
            return current();
        }
        ensureActive(existing);
        return existing;
    }

    public static class FilterValue implements Supplier<Long> {

        @Override
        public Long get() {
            return current();
        }
    }

    public static Long require(Long companyId) {
        if (companyId == null || companyId <= 0) {
            throw new DomainException("La compañía indicada no es válida");
        }
        return companyId;
    }
}
