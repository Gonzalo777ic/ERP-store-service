package com.valeerp.sales.client;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.sales.client.SalesClientDtos.Response;
import com.valeerp.sales.client.SalesClientDtos.WriteRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api/sales/clients")
public class SalesClientController {

    private final SalesClientService clientService;

    public SalesClientController(SalesClientService clientService) {
        this.clientService = clientService;
    }

    @GetMapping
    public List<Response> list() {
        return clientService.list();
    }

    @GetMapping("/order-types")
    public List<Option> orderTypes() {
        return Arrays.stream(ClientOrderType.values())
                .map(type -> new Option(type.name(), type.label()))
                .toList();
    }

    @GetMapping("/commerce-methods")
    public List<Option> commerceMethods() {
        return Arrays.stream(ClientCommerceMethod.values())
                .map(type -> new Option(type.name(), type.label()))
                .toList();
    }

    @GetMapping("/{id}")
    public Response get(@PathVariable Long id) {
        return clientService.get(id);
    }

    @RequiresPermission(WritePermission.SALES_CLIENT_CREATE)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Response create(@RequestBody WriteRequest request) {
        return clientService.create(request);
    }

    @RequiresPermission(WritePermission.SALES_CLIENT_WRITE)
    @PutMapping("/{id}")
    public Response update(@PathVariable Long id, @RequestBody WriteRequest request) {
        return clientService.update(id, request);
    }

    @RequiresPermission(WritePermission.SALES_CLIENT_UNLINK)
    @PostMapping("/{id}/retire")
    public ResponseEntity<Void> retire(@PathVariable Long id) {
        clientService.retire(id);
        return ResponseEntity.noContent().build();
    }

    public record Option(String code, String label) {
    }
}
