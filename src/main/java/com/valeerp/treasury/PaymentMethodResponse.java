package com.valeerp.treasury;

/** {@code type} repite {@code kind} para los clientes legacy de /api/store/payment-methods. */
public record PaymentMethodResponse(
        Long id,
        String code,
        String name,
        String kind,
        String kindLabel,
        boolean requiresReference,
        String type,
        java.time.Instant createdAt, String createdBy, java.time.Instant updatedAt, String updatedBy
) {

    public static PaymentMethodResponse from(PaymentMethod method) {
        return new PaymentMethodResponse(
                method.getId(),
                method.getCode(),
                method.getName(),
                method.getKind().name(),
                method.getKind().label(),
                method.isRequiresReference(),
                method.getType(),
                method.getCreatedAt(), method.getCreatedBy(), method.getUpdatedAt(), method.getUpdatedBy()
        );
    }
}
