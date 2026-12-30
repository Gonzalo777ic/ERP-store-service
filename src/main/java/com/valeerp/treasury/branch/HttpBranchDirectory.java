package com.valeerp.treasury.branch;

import com.valeerp.kernel.company.CompanyHeaderPropagation;
import com.valeerp.kernel.DomainException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;

@Component
public class HttpBranchDirectory implements BranchDirectory {

    private static final String INTEGRATION_HEADER = "X-ValeERP-Integration";
    private static final String BRANCH_PATH = "/api/integration/branches/{id}";
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final String UNAVAILABLE = "No se pudo validar la sucursal en inventario";

    private final RestClient client;
    private final String token;

    public HttpBranchDirectory(@Value("${valeerp.inventory.base-url}") String baseUrl,
                               @Value("${valeerp.integration.token}") String token) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(TIMEOUT);
        factory.setReadTimeout(TIMEOUT);
        this.client = RestClient.builder().requestInterceptor(CompanyHeaderPropagation.INSTANCE).baseUrl(baseUrl).requestFactory(factory).build();
        this.token = token;
    }

    @Override
    public Long companyOf(Long branchId) {
        BranchReference branch;
        try {
            branch = client.get()
                    .uri(BRANCH_PATH, branchId)
                    .header(INTEGRATION_HEADER, token)
                    .retrieve()
                    .body(BranchReference.class);
        } catch (HttpClientErrorException.BadRequest exception) {
            throw new DomainException("La sucursal no existe");
        } catch (RestClientException exception) {
            throw new DomainException(UNAVAILABLE);
        }
        if (branch == null || branch.companyId() == null) {
            throw new DomainException(UNAVAILABLE);
        }
        return branch.companyId();
    }

    record BranchReference(Long id, Long companyId) {
    }
}
