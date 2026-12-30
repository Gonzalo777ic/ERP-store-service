package com.valeerp.demo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.valeerp.kernel.company.CompanyHeaderPropagation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Resuelve por código la sucursal, el almacén y los productos que carga inventario. */
@Component
@ConditionalOnProperty(name = CommercialDemoSeeder.ENABLED, havingValue = "true")
class DemoInventoryClient {

    private static final String BRANCHES_PATH = "/api/integration/branches";
    private static final String SNAPSHOT_PATH = "/api/integration/stock/snapshot";
    private static final String INTEGRATION_HEADER = "X-ValeERP-Integration";

    private final RestClient client;

    DemoInventoryClient(@Value("${valeerp.inventory.base-url}") String baseUrl,
                        @Value("${valeerp.inventory.timeout}") Duration timeout,
                        @Value("${valeerp.integration.token}") String token) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory)
                .requestInterceptor(CompanyHeaderPropagation.INSTANCE)
                .defaultHeader(INTEGRATION_HEADER, token).build();
    }

    /** Vacío mientras inventario no responda o no haya publicado el escenario completo. */
    Optional<Inventory> find() {
        try {
            List<Branch> branches = client.get().uri(BRANCHES_PATH).retrieve()
                    .body(new ParameterizedTypeReference<List<Branch>>() {
                    });
            Snapshot snapshot = client.get().uri(SNAPSHOT_PATH).retrieve().body(Snapshot.class);
            if (branches == null || snapshot == null || snapshot.rows() == null) {
                return Optional.empty();
            }
            return resolve(branches, snapshot.rows());
        } catch (RestClientException ex) {
            return Optional.empty();
        }
    }

    private static Optional<Inventory> resolve(List<Branch> branches, List<Position> rows) {
        Branch branch = branches.stream().filter(found -> DemoScenarioData.BRANCH_CODE.equals(found.code()))
                .findAny().orElse(null);
        if (branch == null) {
            return Optional.empty();
        }
        Long warehouseId = null;
        Map<String, Position> products = new HashMap<>();
        for (Position row : rows) {
            if (DemoScenarioData.WAREHOUSE_CODE.equals(row.warehouseCode()) && row.productSku() != null) {
                warehouseId = row.warehouseId();
                products.put(row.productSku(), row);
            }
        }
        if (warehouseId == null || !products.keySet().containsAll(DemoScenarioData.SKUS)) {
            return Optional.empty();
        }
        String address = branch.address() == null || branch.address().isBlank()
                ? DemoScenarioData.ORIGIN_ADDRESS : branch.address();
        return Optional.of(new Inventory(branch.id(), address, warehouseId, Map.copyOf(products)));
    }

    record Inventory(Long branchId, String branchAddress, Long warehouseId, Map<String, Position> products) {
        Position product(String sku) {
            return products.get(sku);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Branch(Long id, String code, String address) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Snapshot(List<Position> rows) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Position(Long productId, String productSku, String productName, Long warehouseId, String warehouseCode,
                    int availableQty) {
    }
}
