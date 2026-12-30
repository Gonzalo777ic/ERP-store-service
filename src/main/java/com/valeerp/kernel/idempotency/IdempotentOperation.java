package com.valeerp.kernel.idempotency;

import org.springframework.util.AntPathMatcher;

import java.util.Arrays;
import java.util.Optional;

/** Operaciones que aceptan {@link IdempotencyService#HEADER}. */
public enum IdempotentOperation {

    SALE_CONFIRM("/api/store/sales"),
    SALE_ORDER_CONFIRM("/api/sales/orders/{id}/confirm"),
    CUSTOMER_ORDER_PLACE("/api/orders"),
    POS_CHECKOUT("/api/pos/tickets/checkout"),
    POS_POST("/api/pos/tickets/{id}/post"),
    COLLECTION_CREATE("/api/store/collections"),
    COLLECTION_CONFIRM("/api/store/collections/{id}/confirm");

    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    private final String pattern;

    IdempotentOperation(String pattern) {
        this.pattern = pattern;
    }

    public static Optional<IdempotentOperation> of(String path) {
        return Arrays.stream(values()).filter(operation -> MATCHER.match(operation.pattern, path)).findFirst();
    }

    /** La operación incluye el recurso concreto para que una clave no se repita sobre otro documento. */
    public String key(String path) {
        String id = MATCHER.extractUriTemplateVariables(pattern, path).get("id");
        return id == null ? name() : name() + ":" + id;
    }
}
