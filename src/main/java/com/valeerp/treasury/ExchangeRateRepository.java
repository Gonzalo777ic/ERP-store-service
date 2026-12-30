package com.valeerp.treasury;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface ExchangeRateRepository extends JpaRepository<ExchangeRate, Long> {

    Page<ExchangeRate> findByCurrencyCode(String currencyCode, Pageable pageable);

    boolean existsByCurrencyCodeAndRateDate(String currencyCode, LocalDate rateDate);

    List<ExchangeRate> findByCurrencyCodeOrderByRateDateAsc(String currencyCode);
}
