package com.valeerp.accounting.posting;

import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.accounting.LedgerAccount;
import com.valeerp.accounting.LedgerAccountCatalog;
import com.valeerp.treasury.PaymentMethod;
import com.valeerp.treasury.PaymentMethodKind;
import com.valeerp.treasury.PaymentMethodService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Resuelve la cuenta de fondos de un cobro o pago según su método de pago. */
@Service
@Transactional(readOnly = true)
public class PaymentMethodAccountService {

    private final PaymentMethodAccountRepository repository;
    private final PaymentMethodService paymentMethods;
    private final LedgerAccountCatalog catalog;
    private final PostingConfigService config;

    public PaymentMethodAccountService(PaymentMethodAccountRepository repository, PaymentMethodService paymentMethods,
                                       LedgerAccountCatalog catalog, PostingConfigService config) {
        this.repository = repository;
        this.paymentMethods = paymentMethods;
        this.catalog = catalog;
        this.config = config;
    }

    /** Sin método de pago se usa bancos. */
    public Funds resolve(Long companyId, Long paymentMethodId) {
        if (paymentMethodId == null) {
            return new Funds(PostingRole.BANK, null);
        }
        PaymentMethod method = paymentMethods.requireHistorical(paymentMethodId);
        LedgerAccount account = repository.findByCompanyIdAndPaymentMethodId(companyId, paymentMethodId)
                .map(PaymentMethodAccount::getAccount)
                .orElse(null);
        return new Funds(roleOf(method), account);
    }

    public List<MethodAccountView> list(Long companyId) {
        AccountingPolicy.requireCompany(companyId);
        Map<PostingRole, LedgerAccount> defaults = config.accounts(companyId);
        Map<Long, LedgerAccount> configured = new HashMap<>();
        repository.findByCompanyId(companyId).forEach(m -> configured.put(m.getPaymentMethodId(), m.getAccount()));
        return paymentMethods.list().stream().map(method -> {
            LedgerAccount account = configured.get(method.getId());
            LedgerAccount effective = account == null ? defaults.get(roleOf(method)) : account;
            return new MethodAccountView(method.getId(), method.getCode(), method.getName(),
                    method.getKind().name(), effective.ref(), account != null);
        }).toList();
    }

    @Transactional
    public List<MethodAccountView> assign(Long companyId, Long paymentMethodId, String accountCode) {
        AccountingPolicy.requireCompany(companyId);
        paymentMethods.require(paymentMethodId);
        LedgerAccount account = catalog.require(companyId, accountCode);
        PaymentMethodAccount mapping = repository.findByCompanyIdAndPaymentMethodId(companyId, paymentMethodId)
                .orElseGet(() -> PaymentMethodAccount.of(companyId, paymentMethodId, account));
        mapping.assign(account);
        repository.saveAndFlush(mapping);
        return list(companyId);
    }

    private static PostingRole roleOf(PaymentMethod method) {
        return method.getKind() == PaymentMethodKind.CASH ? PostingRole.CASH : PostingRole.BANK;
    }

    public record Funds(PostingRole role, LedgerAccount account) {
    }

    public record MethodAccountView(Long paymentMethodId, String code, String name, String kind,
                                    LedgerAccount.Ref account, boolean configured) {
    }
}
