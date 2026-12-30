package com.valeerp.pos;

import com.valeerp.kernel.company.CompanyHeaderPropagation;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.partner.LocalPriceListRef;
import com.valeerp.partner.LocalPriceListRefRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Obtiene precios del catálogo con la lista configurada en el POS. */
@Component
public class PosPricingClient {

    private static final String PRICES_PATH = "/api/integration/catalog/prices";
    private static final String INTEGRATION_HEADER = "X-ValeERP-Integration";

    private final RestClient client;
    private final String token;
    private final LocalPriceListRefRepository priceListRefRepository;

    public PosPricingClient(@Value("${valeerp.catalog.base-url}") String baseUrl,
                            @Value("${valeerp.integration.token}") String token,
                            LocalPriceListRefRepository priceListRefRepository) {
        this.client = RestClient.builder().requestInterceptor(CompanyHeaderPropagation.INSTANCE).baseUrl(baseUrl).build();
        this.token = token;
        this.priceListRefRepository = priceListRefRepository;
    }

    public Map<Long, PricedProduct> quote(PosConfig config, Collection<Long> productIds, Long partnerId) {
        Optional<LocalPriceListRef> ref = priceListRefRepository.findById(config.getPriceListId())
                .filter(found -> !found.isRetired());
        List<PricedProduct> products;
        try {
            products = client.get()
                    .uri(builder -> builder.path(PRICES_PATH)
                            .queryParam("productIds", productIds)
                            .queryParamIfPresent("priceListId", ref.map(LocalPriceListRef::getCatalogPriceListId))
                            .queryParamIfPresent("priceListCode", ref.map(LocalPriceListRef::getCode))
                            .queryParamIfPresent("partnerId", Optional.ofNullable(partnerId))
                            .build())
                    .header(INTEGRATION_HEADER, token)
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<PricedProduct>>() {
                    });
        } catch (RuntimeException exception) {
            throw new DomainException("No se pudo consultar el catálogo: " + exception.getMessage());
        }
        if (products == null) {
            throw new DomainException("El catálogo no devolvió precios");
        }
        Map<Long, PricedProduct> byId = new LinkedHashMap<>();
        products.forEach(product -> byId.put(product.id(), product));
        return byId;
    }

    public Money requirePrice(PosConfig config, PricedProduct product) {
        if (product == null || product.price() == null) {
            throw new DomainException("El catálogo no devolvió precio para el producto");
        }
        if (product.currency() == null || !config.getCurrency().equalsIgnoreCase(product.currency())) {
            throw new DomainException("La moneda del producto " + product.name() + " (" + product.currency()
                    + ") no coincide con la del POS (" + config.getCurrency() + ")");
        }
        Money price = Money.of(product.price(), config.getCurrency());
        if (price.isNegative()) {
            throw new DomainException("El precio unitario no puede ser negativo");
        }
        return price;
    }

    public record PricedProduct(Long id, String name, BigDecimal price, String currency,
                                Long priceListId, String source) {
    }
}
