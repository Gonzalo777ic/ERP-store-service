package com.valeerp.treasury.ledger;

import com.valeerp.kernel.company.CompanyOwnedRecord;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Aplicación de un anticipo a una CxC o CxP. */
@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "treasury_advance_applications", indexes = {
        @Index(name = "treasury_advance_applications_advance_idx", columnList = "advance_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdvanceApplication extends CompanyOwnedRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "advance_id", nullable = false)
    private Advance advance;

    @Column(name = "document_id", nullable = false)
    private Long documentId;

    @Column(name = "document_number", nullable = false, length = 80)
    private String documentNumber;

    /** Id del cobro (CxC) o del pago (CxP) generado al aplicar. */
    @Column(name = "settlement_id", nullable = false)
    private Long settlementId;

    @Column(name = "applied_on", nullable = false)
    private LocalDate appliedOn;

    @Column(nullable = false, precision = 19, scale = Money.SCALE)
    private BigDecimal amount;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "applied_by", length = 120)
    private String appliedBy;

    static AdvanceApplication create(Advance advance, Long documentId, String documentNumber, Long settlementId,
                                     LocalDate appliedOn, Money amount, String actor) {
        AdvanceApplication application = new AdvanceApplication();
        application.advance = advance;
        application.documentId = documentId;
        application.documentNumber = documentNumber;
        application.settlementId = settlementId;
        application.appliedOn = appliedOn;
        application.amount = amount.amount();
        application.currencyCode = amount.currency();
        application.appliedBy = actor;
        return application;
    }

    public Money money() {
        return Money.of(amount, currencyCode);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof AdvanceApplication that && id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
