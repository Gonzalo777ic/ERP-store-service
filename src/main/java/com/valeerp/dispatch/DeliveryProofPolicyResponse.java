package com.valeerp.dispatch;

import java.util.Arrays;
import java.util.List;

/**
 * Catálogos y límites de la constancia de entrega para que el cliente arme el formulario.
 */
public record DeliveryProofPolicyResponse(
        List<OutcomeOption> outcomes,
        List<FailureReasonOption> failureReasons,
        int receiverNameMaxLength,
        int observationsMaxLength
) {

    public static DeliveryProofPolicyResponse current() {
        return new DeliveryProofPolicyResponse(
                Arrays.stream(DeliveryOutcome.values())
                        .map(outcome -> new OutcomeOption(outcome.name(), outcome.label(),
                                outcome.requiresReceiver(), outcome.requiresFailureReason(),
                                outcome.closesDelivery()))
                        .toList(),
                Arrays.stream(DeliveryFailureReason.values())
                        .map(reason -> new FailureReasonOption(reason.name(), reason.label(),
                                reason.requiresObservations()))
                        .toList(),
                DispatchGuidePolicy.RECEIVER_NAME_MAX_LENGTH,
                DispatchGuidePolicy.OBSERVATIONS_MAX_LENGTH
        );
    }

    public record OutcomeOption(String key, String label, boolean requiresReceiver,
                                boolean requiresFailureReason, boolean closesDelivery) {
    }

    public record FailureReasonOption(String key, String label, boolean requiresObservations) {
    }
}
