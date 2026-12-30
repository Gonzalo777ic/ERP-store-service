package com.valeerp.accounting.posting;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.accounting.AccountingRoles;
import com.valeerp.accounting.posting.PaymentMethodAccountService.MethodAccountView;
import com.valeerp.accounting.posting.PostingConfigService.ConfigRequest;
import com.valeerp.accounting.posting.PostingConfigService.ConfigView;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/accounting/posting-config")
@PreAuthorize(AccountingRoles.READ)
public class PostingConfigController {

    private final PostingConfigService service;
    private final PaymentMethodAccountService methodAccounts;

    public PostingConfigController(PostingConfigService service, PaymentMethodAccountService methodAccounts) {
        this.methodAccounts = methodAccounts;
        this.service = service;
    }

    @GetMapping
    public ConfigView get(@RequestParam Long companyId) {
        return service.view(companyId);
    }

    @RequiresPermission(WritePermission.ACCOUNTING_POSTING_CONFIG_WRITE)
    @PutMapping
    @PreAuthorize(AccountingRoles.WRITE)
    public ConfigView update(@RequestParam Long companyId, @RequestBody ConfigRequest request) {
        return service.update(companyId, request);
    }

    @GetMapping("/payment-methods")
    public List<MethodAccountView> paymentMethods(@RequestParam Long companyId) {
        return methodAccounts.list(companyId);
    }

    @RequiresPermission(WritePermission.ACCOUNTING_POSTING_CONFIG_WRITE)
    @PutMapping("/payment-methods/{paymentMethodId}")
    @PreAuthorize(AccountingRoles.WRITE)
    public List<MethodAccountView> assignPaymentMethod(@RequestParam Long companyId,
                                                       @PathVariable Long paymentMethodId,
                                                       @RequestBody MethodAccountRequest request) {
        return methodAccounts.assign(companyId, paymentMethodId, request.accountCode());
    }

    public record MethodAccountRequest(String accountCode) {
    }
}
