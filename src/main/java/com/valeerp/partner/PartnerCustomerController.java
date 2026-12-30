package com.valeerp.partner;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.kernel.api.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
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
@RequestMapping("/api/partners/customers")
public class PartnerCustomerController {

    private static final int DEFAULT_PAGE_SIZE = 20;

    private final PartnerCustomerService customerService;

    public PartnerCustomerController(PartnerCustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping
    public PageResponse<PartnerCustomerView> list(@PageableDefault(size = DEFAULT_PAGE_SIZE) Pageable pageable) {
        return PageResponse.from(customerService.list(pageable));
    }

    @GetMapping("/catalog")
    public Catalog catalog() {
        return new Catalog(
                Arrays.stream(CustomerDocumentKind.values())
                        .map(kind -> new DocumentKindOption(kind.name(), kind.label(), kind.naturalPerson()))
                        .toList(),
                Arrays.stream(CustomerOrderKind.values()).map(kind -> new Option(kind.name(), kind.label())).toList(),
                Arrays.stream(CustomerCommerceMethod.values())
                        .map(method -> new Option(method.name(), method.label())).toList());
    }

    @GetMapping("/{id:\\d+}")
    public PartnerCustomerView get(@PathVariable Long id) {
        return customerService.get(id);
    }

    @RequiresPermission(WritePermission.SALES_CLIENT_CREATE)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PartnerCustomerView create(@RequestBody PartnerCustomerData data) {
        return customerService.create(data);
    }

    @RequiresPermission(WritePermission.SALES_CLIENT_WRITE)
    @PutMapping("/{id:\\d+}")
    public PartnerCustomerView update(@PathVariable Long id, @RequestBody PartnerCustomerData data) {
        return customerService.update(id, data);
    }

    @RequiresPermission(WritePermission.SALES_CLIENT_UNLINK)
    @PostMapping("/{id:\\d+}/retire")
    public ResponseEntity<Void> retire(@PathVariable Long id) {
        customerService.retire(id);
        return ResponseEntity.noContent().build();
    }

    public record Catalog(List<DocumentKindOption> documentKinds, List<Option> orderTypes,
                          List<Option> commerceMethods) {
    }

    public record DocumentKindOption(String code, String label, boolean naturalPerson) {
    }

    public record Option(String code, String label) {
    }
}
