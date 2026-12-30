package com.valeerp.dispatch;

import com.valeerp.kernel.company.CompanyOwnedRecord;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.DomainException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Constancia de un intento de entrega. Solo se crea desde {@link DispatchGuide}
 * y no se modifica después: cada intento queda en el historial.
 */
@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "dispatch_delivery_proofs", indexes = {
        @Index(name = "dispatch_delivery_proofs_guide_idx", columnList = "dispatch_guide_id")
})
public class DeliveryProof extends CompanyOwnedRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dispatch_guide_id", nullable = false)
    private DispatchGuide guide;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = DispatchGuidePolicy.DELIVERY_OUTCOME_LENGTH)
    private DeliveryOutcome outcome;

    @Column(name = "receiver_name", length = DispatchGuidePolicy.RECEIVER_NAME_MAX_LENGTH)
    private String receiverName;

    @Column(length = DispatchGuidePolicy.OBSERVATIONS_MAX_LENGTH)
    private String observations;

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_reason", length = DispatchGuidePolicy.FAILURE_REASON_LENGTH)
    private DeliveryFailureReason failureReason;

    @Column(name = "carrier_id")
    private Long carrierId;

    @Column(name = "carrier_name", length = Carrier.NAME_MAX)
    private String carrierName;

    @Column(name = "carrier_code", length = Carrier.CODE_MAX)
    private String carrierCode;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    protected DeliveryProof() {
    }

    static DeliveryProof record(DispatchGuide guide, DeliveryOutcome outcome, String receiverName,
                                String observations, DeliveryFailureReason failureReason, Instant when) {
        if (guide == null) {
            throw new DomainException("La constancia de entrega exige una guía");
        }
        if (outcome == null) {
            throw new DomainException("El resultado de la entrega es obligatorio");
        }
        if (when == null) {
            throw new DomainException("La fecha de la constancia es obligatoria");
        }
        String receiver = optionalText(receiverName, "El nombre de quien recibe",
                DispatchGuidePolicy.RECEIVER_NAME_MAX_LENGTH);
        String notes = optionalText(observations, "Las observaciones",
                DispatchGuidePolicy.OBSERVATIONS_MAX_LENGTH);
        if (outcome.requiresReceiver() && receiver == null) {
            throw new DomainException("El nombre de quien recibe es obligatorio");
        }
        if (outcome.requiresFailureReason() && failureReason == null) {
            throw new DomainException("El motivo de la entrega fallida es obligatorio");
        }
        if (!outcome.requiresFailureReason() && failureReason != null) {
            throw new DomainException("Una entrega conforme no lleva motivo de fallo");
        }
        if (failureReason != null && failureReason.requiresObservations() && notes == null) {
            throw new DomainException("Describa el motivo de la entrega fallida en las observaciones");
        }
        DeliveryProof proof = new DeliveryProof();
        proof.guide = guide;
        proof.outcome = outcome;
        proof.receiverName = receiver;
        proof.observations = notes;
        proof.failureReason = failureReason;
        proof.carrierId = guide.getCarrierId();
        proof.carrierName = guide.getCarrierName();
        proof.carrierCode = guide.getCarrierCode();
        proof.recordedAt = when;
        return proof;
    }

    public Long getId() { return id; }
    public DeliveryOutcome getOutcome() { return outcome; }
    public String getReceiverName() { return receiverName; }
    public String getObservations() { return observations; }
    public DeliveryFailureReason getFailureReason() { return failureReason; }
    public Long getCarrierId() { return carrierId; }
    public String getCarrierName() { return carrierName; }
    public String getCarrierCode() { return carrierCode; }
    public Instant getRecordedAt() { return recordedAt; }

    private static String optionalText(String value, String label, int max) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > max) {
            throw new DomainException(label + " supera la longitud permitida");
        }
        return trimmed;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof DeliveryProof proof)) {
            return false;
        }
        return id != null && id.equals(proof.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
