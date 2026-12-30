package com.valeerp.treasury;

import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.Currency;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.company.CompanyOwnedMaster;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;

/** Tipo de cambio manual: unidades de moneda base por una unidad de moneda extranjera. */
@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "exchange_rates")
@SQLRestriction("deleted_at IS NULL")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ExchangeRate extends CompanyOwnedMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "rate_date", nullable = false)
    private LocalDate rateDate;

    @Column(name = "rate", nullable = false, precision = 19, scale = TreasuryPolicy.EXCHANGE_RATE_SCALE)
    private BigDecimal rate;

    public static ExchangeRate create(String currencyCode, LocalDate rateDate, BigDecimal rate) {
        String currency = Currency.of(currencyCode).code();
        if (currency.equals(TreasuryPolicy.baseCurrency())) {
            throw new DomainException("La moneda base no requiere tipo de cambio");
        }
        if (rateDate == null) {
            throw new DomainException("La fecha del tipo de cambio es obligatoria");
        }
        ExchangeRate exchangeRate = new ExchangeRate();
        exchangeRate.currencyCode = currency;
        exchangeRate.rateDate = rateDate;
        exchangeRate.changeRate(rate);
        return exchangeRate;
    }

    public void changeRate(BigDecimal value) {
        if (value == null || value.signum() <= 0) {
            throw new DomainException("El tipo de cambio debe ser mayor que cero");
        }
        BigDecimal scaled = value.setScale(TreasuryPolicy.EXCHANGE_RATE_SCALE, RoundingMode.HALF_UP);
        if (scaled.signum() <= 0) {
            throw new DomainException("El tipo de cambio es demasiado pequeño");
        }
        this.rate = scaled;
    }

    public Money toBase(Money amount) {
        if (!currencyCode.equals(amount.currency())) {
            throw new DomainException("El tipo de cambio no corresponde a la moneda del importe");
        }
        return Money.of(amount.amount().multiply(rate), TreasuryPolicy.baseCurrency());
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ExchangeRate that)) {
            return false;
        }
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
