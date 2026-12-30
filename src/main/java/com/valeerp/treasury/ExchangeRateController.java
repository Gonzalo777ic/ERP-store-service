package com.valeerp.treasury;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.SelfServiceEndpoint;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.kernel.Currency;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.api.PageResponse;
import com.valeerp.treasury.CurrencyConversionService.Conversion;
import com.valeerp.treasury.CurrencyConversionService.ConversionRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/treasury/exchange-rates")
public class ExchangeRateController {

    private final ExchangeRateService exchangeRateService;
    private final CurrencyConversionService conversionService;

    public ExchangeRateController(ExchangeRateService exchangeRateService, CurrencyConversionService conversionService) {
        this.exchangeRateService = exchangeRateService;
        this.conversionService = conversionService;
    }

    @GetMapping("/settings")
    public Settings settings() {
        return new Settings(TreasuryPolicy.baseCurrency(), TreasuryPolicy.EXCHANGE_RATE_SCALE,
                TreasuryPolicy.CONVERSION_BATCH_MAX);
    }

    @GetMapping
    public PageResponse<ExchangeRateResponse> list(
            @RequestParam(required = false) String currency,
            @PageableDefault(size = TreasuryPolicy.DEFAULT_PAGE_SIZE, sort = "rateDate",
                    direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.from(exchangeRateService.list(currency, pageable).map(ExchangeRateResponse::from));
    }

    @RequiresPermission(WritePermission.ACCOUNTING_EXCHANGE_RATE_CREATE)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ExchangeRateResponse create(@RequestBody ExchangeRateRequest request) {
        return ExchangeRateResponse.from(exchangeRateService.create(request.currency(), request.rateDate(), request.rate()));
    }

    @RequiresPermission(WritePermission.ACCOUNTING_EXCHANGE_RATE_WRITE)
    @PutMapping("/{id}")
    public ExchangeRateResponse update(@PathVariable Long id, @RequestBody ExchangeRateRequest request) {
        return ExchangeRateResponse.from(exchangeRateService.update(id, request.rate()));
    }

    @RequiresPermission(WritePermission.ACCOUNTING_EXCHANGE_RATE_UNLINK)
    @PostMapping("/{id}/retire")
    public ResponseEntity<Void> retire(@PathVariable Long id) {
        exchangeRateService.retire(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/convert")
    public Conversion convert(@RequestParam BigDecimal amount,
                              @RequestParam String currency,
                              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        Conversion result = conversionService.convert(Money.of(amount, Currency.of(currency).code()), date);
        if (!result.available()) {
            throw new DomainException("No hay tipo de cambio vigente para " + result.original().currency()
                    + " al " + result.date());
        }
        return result;
    }

    @SelfServiceEndpoint
    @PostMapping("/convert-batch")
    public List<Conversion> convertBatch(@RequestBody List<ConversionRequest> requests) {
        return conversionService.convertAll(requests);
    }

    public record Settings(String baseCurrency, int rateScale, int batchMax) {
    }

    public record ExchangeRateRequest(String currency, LocalDate rateDate, BigDecimal rate) {
    }

    public record ExchangeRateResponse(Long id, String currency, LocalDate rateDate, BigDecimal rate,
                                       String baseCurrency,
                                       java.time.Instant createdAt, String createdBy, java.time.Instant updatedAt, String updatedBy) {
        static ExchangeRateResponse from(ExchangeRate rate) {
            return new ExchangeRateResponse(rate.getId(), rate.getCurrencyCode(), rate.getRateDate(), rate.getRate(),
                    TreasuryPolicy.baseCurrency(),
                    rate.getCreatedAt(), rate.getCreatedBy(), rate.getUpdatedAt(), rate.getUpdatedBy());
        }
    }
}
