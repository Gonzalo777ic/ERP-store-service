package com.valeerp.treasury;

import com.valeerp.kernel.Actors;
import com.valeerp.kernel.Currency;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.TimeProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

@Service
public class ExchangeRateService {

    private final ExchangeRateRepository repository;
    private final TimeProvider timeProvider;

    public ExchangeRateService(ExchangeRateRepository repository, TimeProvider timeProvider) {
        this.repository = repository;
        this.timeProvider = timeProvider;
    }

    public Page<ExchangeRate> list(String currency, Pageable pageable) {
        if (currency == null || currency.isBlank()) {
            return repository.findAll(pageable);
        }
        return repository.findByCurrencyCode(Currency.of(currency).code(), pageable);
    }

    @Transactional
    public ExchangeRate create(String currency, LocalDate rateDate, BigDecimal rate) {
        ExchangeRate created = ExchangeRate.create(currency, rateDate, rate);
        if (repository.existsByCurrencyCodeAndRateDate(created.getCurrencyCode(), created.getRateDate())) {
            throw new DomainException("Ya existe un tipo de cambio para esa moneda y fecha");
        }
        return repository.save(created);
    }

    @Transactional
    public ExchangeRate update(Long id, BigDecimal rate) {
        ExchangeRate exchangeRate = require(id);
        exchangeRate.changeRate(rate);
        return repository.save(exchangeRate);
    }

    @Transactional
    public void retire(Long id) {
        ExchangeRate exchangeRate = require(id);
        exchangeRate.retire(Actors.currentActor(), timeProvider.now());
        repository.save(exchangeRate);
    }

    private ExchangeRate require(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Tipo de cambio no encontrado"));
    }
}
