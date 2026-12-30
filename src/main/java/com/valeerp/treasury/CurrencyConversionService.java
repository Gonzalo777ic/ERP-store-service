package com.valeerp.treasury;

import com.valeerp.kernel.Currency;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.TimeProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * Convierte importes a la moneda base con el último tipo de cambio manual vigente en la fecha indicada.
 */
@Service
public class CurrencyConversionService {

    private final ExchangeRateRepository repository;
    private final TimeProvider timeProvider;

    public CurrencyConversionService(ExchangeRateRepository repository, TimeProvider timeProvider) {
        this.repository = repository;
        this.timeProvider = timeProvider;
    }

    @Transactional(readOnly = true)
    public Conversion convert(Money amount, LocalDate date) {
        return converter().convert(amount, date == null ? TreasuryPolicy.today(timeProvider.now()) : date);
    }

    @Transactional(readOnly = true)
    public List<Conversion> convertAll(List<ConversionRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            return List.of();
        }
        if (requests.size() > TreasuryPolicy.CONVERSION_BATCH_MAX) {
            throw new DomainException("Demasiados importes para convertir en una sola consulta");
        }
        Converter converter = converter();
        LocalDate today = TreasuryPolicy.today(timeProvider.now());
        return requests.stream()
                .map(request -> {
                    if (request == null || request.amount() == null) {
                        throw new DomainException("El importe a convertir es obligatorio");
                    }
                    Money money = Money.of(request.amount(), Currency.of(request.currency()).code());
                    Conversion result = converter.convert(money, request.date() == null ? today : request.date());
                    return result.withKey(request.key());
                })
                .toList();
    }

    /** Conversor con caché por moneda para recorrer muchos documentos. */
    public Converter converter() {
        return new Converter(repository);
    }

    public static final class Converter {

        private final ExchangeRateRepository repository;
        private final Map<String, NavigableMap<LocalDate, ExchangeRate>> cache = new HashMap<>();

        private Converter(ExchangeRateRepository repository) {
            this.repository = repository;
        }

        public Conversion convert(Money amount, LocalDate date) {
            String base = TreasuryPolicy.baseCurrency();
            if (base.equals(amount.currency())) {
                return new Conversion(null, MoneyDto.from(amount), MoneyDto.from(amount), BigDecimal.ONE, date, date);
            }
            Map.Entry<LocalDate, ExchangeRate> entry = ratesOf(amount.currency()).floorEntry(date);
            if (entry == null) {
                return new Conversion(null, MoneyDto.from(amount), null, null, null, date);
            }
            ExchangeRate rate = entry.getValue();
            return new Conversion(null, MoneyDto.from(amount), MoneyDto.from(rate.toBase(amount)),
                    rate.getRate(), rate.getRateDate(), date);
        }

        private NavigableMap<LocalDate, ExchangeRate> ratesOf(String currency) {
            return cache.computeIfAbsent(currency, code -> {
                NavigableMap<LocalDate, ExchangeRate> rates = new TreeMap<>();
                repository.findByCurrencyCodeOrderByRateDateAsc(code).forEach(rate -> rates.put(rate.getRateDate(), rate));
                return rates;
            });
        }
    }

    public record ConversionRequest(String key, BigDecimal amount, String currency, LocalDate date) {
    }

    /** {@code converted} es nulo cuando no hay tipo de cambio vigente. */
    public record Conversion(String key, MoneyDto original, MoneyDto converted, BigDecimal rate,
                             LocalDate rateDate, LocalDate date) {

        Conversion withKey(String newKey) {
            return new Conversion(newKey, original, converted, rate, rateDate, date);
        }

        public boolean available() {
            return converted != null;
        }
    }
}
