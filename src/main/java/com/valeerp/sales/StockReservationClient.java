package com.valeerp.sales;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.valeerp.kernel.company.CompanyHeaderPropagation;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.company.CompanyContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.List;

/** Reserva síncrona de stock en inventario. */
@Component
public class StockReservationClient {

    private static final Logger log = LoggerFactory.getLogger(StockReservationClient.class);
    private static final String PATH = "/api/integration/stock/reservations";
    private static final String INTEGRATION_HEADER = "X-ValeERP-Integration";
    static final String UNAVAILABLE_CODE = "INVENTORY_UNAVAILABLE";

    private final RestClient client;

    public StockReservationClient(@Value("${valeerp.inventory.base-url}") String baseUrl,
                                  @Value("${valeerp.inventory.timeout}") Duration timeout,
                                  @Value("${valeerp.integration.token}") String token) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);
        this.client = RestClient.builder().requestInterceptor(CompanyHeaderPropagation.INSTANCE).baseUrl(baseUrl).requestFactory(factory)
                .defaultHeader(INTEGRATION_HEADER, token).build();
    }

    public void reserve(String service, Long referenceId, Long branchId, List<StockClient.StockLine> lines) {
        ReservationResponse response;
        try {
            response = client.post().uri(PATH)
                    .body(new ReservationRequest(service, referenceId, branchId, lines, CompanyContext.current()))
                    .retrieve().body(ReservationResponse.class);
        } catch (HttpClientErrorException.BadRequest ex) {
            String message = ex.getResponseBodyAsString();
            throw new DomainException(message.isBlank() ? "Inventario rechazó la reserva de stock" : message);
        } catch (RestClientException ex) {
            log.warn("No se pudo reservar stock para {}-{}: {}", service, referenceId, ex.getMessage());
            throw new DomainException(UNAVAILABLE_CODE,
                    "No se pudo validar el stock en inventario. Intente nuevamente.");
        }
        Long reserved = response == null ? null : response.warehouseId();
        if (reserved != null && lines.stream()
                .anyMatch(line -> line.warehouseId() != null && !line.warehouseId().equals(reserved))) {
            releaseQuietly(service, referenceId);
            throw new DomainException("El almacén indicado no es el almacén de la sucursal");
        }
    }

    /** Mejor esfuerzo: la caducidad de inventario cubre un fallo. */
    public void confirmQuietly(String service, Long referenceId) {
        notify(service, referenceId, "confirm");
    }

    public void releaseQuietly(String service, Long referenceId) {
        notify(service, referenceId, "release");
    }

    private void notify(String service, Long referenceId, String action) {
        try {
            client.post().uri(PATH + "/{service}/{id}/{action}", service, referenceId, action)
                    .retrieve().toBodilessEntity();
        } catch (RestClientException ex) {
            log.warn("No se pudo {} la reserva {}-{}: {}", action, service, referenceId, ex.getMessage());
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ReservationResponse(Long warehouseId) {
    }

    record ReservationRequest(String referenceService, Long referenceId, Long branchId,
                              List<StockClient.StockLine> lines, Long companyId) {
    }
}
