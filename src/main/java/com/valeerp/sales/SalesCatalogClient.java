package com.valeerp.sales;

import com.valeerp.kernel.company.CompanyHeaderPropagation;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.partner.LocalPriceListRef;
import com.valeerp.partner.Partner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriBuilder;

import java.math.BigDecimal;
import java.net.URI;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/** Precio y coste de productos desde la integración de catálogo existente. */
@Component
public class SalesCatalogClient {

    private static final String PRODUCTS_PATH = "/api/integration/catalog/sales/products";
    private static final String QUOTES_PATH = "/api/integration/catalog/sales/quotes";
    private static final String INTEGRATION_HEADER = "X-ValeERP-Integration";

    private final RestClient client;
    private final String token;

    public SalesCatalogClient(@Value("${valeerp.catalog.base-url}") String baseUrl,
                              @Value("${valeerp.integration.token}") String token) {
        this.client = RestClient.builder().requestInterceptor(CompanyHeaderPropagation.INSTANCE).baseUrl(baseUrl).build();
        this.token = token;
    }

    public List<ProductOption> search(String search) {
        return fetch(builder -> builder.path(PRODUCTS_PATH)
                        .queryParam("search", search == null ? "" : search)
                        .build(),
                new ParameterizedTypeReference<List<ProductOption>>() {
                });
    }

    public Map<Long, Quote> quote(Collection<Long> productIds, Partner partner) {
        Map<Long, Quote> byId = new HashMap<>();
        if (productIds.isEmpty()) {
            return byId;
        }
        Optional<LocalPriceListRef> ref = Optional.ofNullable(partner.getPriceListRef())
                .filter(found -> !found.isRetired());
        List<Quote> quotes = fetch(builder -> builder.path(QUOTES_PATH)
                        .queryParam("productIds", productIds)
                        .queryParamIfPresent("priceListId", ref.map(LocalPriceListRef::getCatalogPriceListId))
                        .queryParamIfPresent("priceListCode", ref.map(LocalPriceListRef::getCode))
                        .queryParam("partnerId", partner.getId())
                        .build(),
                new ParameterizedTypeReference<List<Quote>>() {
                });
        quotes.forEach(quote -> byId.put(quote.id(), quote));
        return byId;
    }

    public static Quote require(Map<Long, Quote> quotes, Long productId) {
        Quote quote = quotes.get(productId);
        if (quote == null) {
            throw new DomainException("El catálogo no devolvió el producto " + productId);
        }
        return quote;
    }

    private <T> List<T> fetch(Function<UriBuilder, URI> uri, ParameterizedTypeReference<List<T>> type) {
        List<T> body;
        try {
            body = client.get().uri(uri).header(INTEGRATION_HEADER, token).retrieve().body(type);
        } catch (RuntimeException exception) {
            throw new DomainException("No se pudo consultar el catálogo: " + exception.getMessage());
        }
        if (body == null) {
            throw new DomainException("El catálogo no devolvió datos");
        }
        return body;
    }

    public record ProductOption(Long id, String sku, String name, BigDecimal price, String currency) {
    }

    public record Quote(Long id, String name, BigDecimal price, String currency,
                        BigDecimal cost, String costCurrency) {

        public Money priceIn(String orderCurrency) {
            if (price == null) {
                throw new DomainException("El catálogo no devolvió precio para " + name);
            }
            if (currency == null || !orderCurrency.equalsIgnoreCase(currency)) {
                throw new DomainException("La moneda del producto " + name + " (" + currency
                        + ") no coincide con la de la cotización (" + orderCurrency + ")");
            }
            Money money = Money.of(price, orderCurrency);
            if (money.isNegative()) {
                throw new DomainException("El precio unitario no puede ser negativo");
            }
            return money;
        }

        /** Coste desconocido si el catálogo no lo informa en la moneda del pedido. */
        public Money costIn(String orderCurrency) {
            if (cost == null || costCurrency == null || !orderCurrency.equalsIgnoreCase(costCurrency)) {
                return null;
            }
            return Money.of(cost, orderCurrency);
        }
    }
}
