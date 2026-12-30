package com.valeerp.reports;

import com.valeerp.kernel.company.CompanyHeaderPropagation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@Component
public class HttpInventoryReportSource implements InventoryReportSource {

    private static final Logger LOG = LoggerFactory.getLogger(HttpInventoryReportSource.class);
    private static final String INTEGRATION_HEADER = "X-ValeERP-Integration";
    private static final String SNAPSHOT_PATH = "/api/integration/stock/snapshot";
    private static final String PRODUCTS_PATH = "/api/integration/stock/products";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(15);
    private static final String UNAVAILABLE = "Inventario no está disponible para generar el reporte.";

    private final RestClient client;
    private final String token;

    public HttpInventoryReportSource(@Value("${valeerp.inventory.base-url}") String baseUrl,
                                     @Value("${valeerp.integration.token}") String token) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(CONNECT_TIMEOUT);
        factory.setReadTimeout(READ_TIMEOUT);
        this.client = RestClient.builder().requestInterceptor(CompanyHeaderPropagation.INSTANCE).baseUrl(baseUrl).requestFactory(factory).build();
        this.token = token;
    }

    @Override
    public StockSnapshot stockSnapshot() {
        StockSnapshot snapshot = fetch(() -> client.get()
                .uri(SNAPSHOT_PATH)
                .header(INTEGRATION_HEADER, token)
                .retrieve()
                .body(StockSnapshot.class));
        if (snapshot.asOf() == null || snapshot.rows() == null) {
            throw new ReportSourceUnavailableException(UNAVAILABLE, null);
        }
        return snapshot;
    }

    @Override
    public Map<Long, ProductReference> productReferences(Collection<Long> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        String ids = productIds.stream().map(String::valueOf).collect(Collectors.joining(","));
        List<ProductReference> references = fetch(() -> client.get()
                .uri(builder -> builder.path(PRODUCTS_PATH).queryParam("ids", ids).build())
                .header(INTEGRATION_HEADER, token)
                .retrieve()
                .body(new ParameterizedTypeReference<List<ProductReference>>() {
                }));
        Map<Long, ProductReference> byId = new HashMap<>();
        for (ProductReference reference : references) {
            byId.put(reference.id(), reference);
        }
        return byId;
    }

    private <T> T fetch(Supplier<T> request) {
        T body;
        try {
            body = request.get();
        } catch (RuntimeException exception) {
            LOG.warn("Fallo al consultar inventario para reportes", exception);
            throw new ReportSourceUnavailableException(UNAVAILABLE, exception);
        }
        if (body == null) {
            throw new ReportSourceUnavailableException(UNAVAILABLE, null);
        }
        return body;
    }
}
