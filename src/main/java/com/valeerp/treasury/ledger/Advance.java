package com.valeerp.treasury.ledger;

import com.valeerp.kernel.DomainEntity;
import jakarta.persistence.EntityListeners;
import com.valeerp.kernel.company.CompanyGuard;
import com.valeerp.kernel.company.CompanyOwned;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.treasury.TreasuryPolicy;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Anticipo de cliente o a proveedor. Libro: se aplica a documentos o se anula por estado. */
@Entity
@EntityListeners(CompanyGuard.class)
@Filter(name = CompanyContext.FILTER)
@Table(name = "treasury_advances", indexes = {
        @Index(name = "treasury_advances_scope_idx", columnList = "company_id, side, counterparty_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Advance extends DomainEntity implements CompanyOwned {

    private static final int REFERENCE_MAX_LENGTH = 60;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CounterpartySide side;

    @Column(name = "counterparty_id", nullable = false)
    private Long counterpartyId;

    @Column(name = "advance_date", nullable = false)
    private LocalDate advanceDate;

    @Column(nullable = false, precision = 19, scale = Money.SCALE)
    private BigDecimal amount;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "payment_method_id", nullable = false)
    private Long paymentMethodId;

    @Column(name = "bank_account_id")
    private Long bankAccountId;

    @Column(name = "cash_session_id")
    private Long cashSessionId;

    @Column(length = REFERENCE_MAX_LENGTH)
    private String reference;

    @Column(length = TreasuryPolicy.CONCEPT_MAX_LENGTH)
    private String concept;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AdvanceStatus status;

    @Column(name = "cash_movement_id")
    private Long cashMovementId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "created_by", length = 120)
    private String createdBy;

    @Column(name = "voided_at")
    private Instant voidedAt;

    @Getter(AccessLevel.NONE)
    @OneToMany(mappedBy = "advance", cascade = CascadeType.ALL)
    @OrderBy("id ASC")
    private List<AdvanceApplication> applications = new ArrayList<>();

    public static Advance register(Long companyId, CounterpartySide side, Long counterpartyId, LocalDate date,
                                   Money money, Long paymentMethodId, Long bankAccountId, Long cashSessionId,
                                   String reference, String concept, String actor, Instant when) {
        if (companyId == null || side == null || counterpartyId == null) {
            throw new DomainException("El anticipo exige compañía y contraparte");
        }
        if (date == null) {
            throw new DomainException("La fecha del anticipo es obligatoria");
        }
        if (money == null || !money.isPositive()) {
            throw new DomainException("El importe del anticipo debe ser positivo");
        }
        if (paymentMethodId == null) {
            throw new DomainException("El método de pago es obligatorio");
        }
        if ((bankAccountId == null) == (cashSessionId == null)) {
            throw new DomainException("Indica una cuenta bancaria o una sesión de caja");
        }
        Advance advance = new Advance();
        advance.companyId = companyId;
        advance.side = side;
        advance.counterpartyId = counterpartyId;
        advance.advanceDate = date;
        advance.amount = money.amount();
        advance.currencyCode = money.currency();
        advance.paymentMethodId = paymentMethodId;
        advance.bankAccountId = bankAccountId;
        advance.cashSessionId = cashSessionId;
        advance.reference = text(reference, REFERENCE_MAX_LENGTH, "La referencia");
        advance.concept = text(concept, TreasuryPolicy.CONCEPT_MAX_LENGTH, "El concepto");
        advance.status = AdvanceStatus.OPEN;
        advance.createdBy = actor;
        advance.createdAt = when;
        return advance;
    }

    public void linkMovement(Long movementId) {
        this.cashMovementId = movementId;
    }

    public String number() {
        return "ANT-" + id;
    }

    public Money money() {
        return Money.of(amount, currencyCode);
    }

    public Money applied() {
        return applications.stream().map(AdvanceApplication::money).reduce(Money.zero(currencyCode), Money::plus);
    }

    public Money available() {
        return status == AdvanceStatus.VOIDED ? Money.zero(currencyCode) : money().minus(applied());
    }

    public void requireApplicable(Money value) {
        if (status != AdvanceStatus.OPEN) {
            throw new DomainException("El anticipo no tiene saldo disponible");
        }
        if (value == null || !value.isPositive()) {
            throw new DomainException("El importe a aplicar debe ser positivo");
        }
        if (!currencyCode.equals(value.currency())) {
            throw new DomainException("La moneda no coincide con el anticipo");
        }
        if (value.greaterThan(available())) {
            throw new DomainException("El importe supera el saldo disponible del anticipo");
        }
    }

    public void apply(Long documentId, String documentNumber, Long settlementId, LocalDate on, Money value,
                      String actor) {
        requireApplicable(value);
        applications.add(AdvanceApplication.create(this, documentId, documentNumber, settlementId, on, value, actor));
        if (available().isZero()) {
            this.status = AdvanceStatus.APPLIED;
        }
    }

    public void voidAdvance(Instant when) {
        if (status == AdvanceStatus.VOIDED) {
            throw new DomainException("El anticipo ya está anulado");
        }
        if (!applications.isEmpty()) {
            throw new DomainException("No se puede anular un anticipo con aplicaciones");
        }
        this.status = AdvanceStatus.VOIDED;
        this.voidedAt = when;
    }

    public List<AdvanceApplication> getApplications() {
        return Collections.unmodifiableList(applications);
    }

    private static String text(String value, int max, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > max) {
            throw new DomainException(label + " excede la longitud permitida");
        }
        return trimmed;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Advance that && id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
