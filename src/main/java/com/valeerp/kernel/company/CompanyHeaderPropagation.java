package com.valeerp.kernel.company;

import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import java.io.IOException;

/** Propaga la compañía activa en las llamadas a otros servicios. */
public final class CompanyHeaderPropagation implements ClientHttpRequestInterceptor {

    public static final CompanyHeaderPropagation INSTANCE = new CompanyHeaderPropagation();

    private CompanyHeaderPropagation() {
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        if (!request.getHeaders().containsKey(CompanyContext.HEADER)) {
            request.getHeaders().set(CompanyContext.HEADER, CompanyContext.current().toString());
        }
        return execution.execute(request, body);
    }
}
