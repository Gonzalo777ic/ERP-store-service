package com.valeerp.receivable;

import com.valeerp.customer.Customer;
import com.valeerp.customer.CustomerRepository;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.sales.OutstandingReceivables;
import com.valeerp.store.service.model.AccountsReceivable;
import com.valeerp.store.service.repository.AccountsReceivableRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;

/** Saldo de CxC de las proyecciones de cliente del partner. */
@Component
public class ReceivableOutstandingAdapter implements OutstandingReceivables {

    private final AccountsReceivableRepository receivableRepository;
    private final CustomerRepository customerRepository;

    public ReceivableOutstandingAdapter(AccountsReceivableRepository receivableRepository,
                                        CustomerRepository customerRepository) {
        this.receivableRepository = receivableRepository;
        this.customerRepository = customerRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Money outstandingFor(Long partnerId, String currency) {
        Money total = Money.zero(currency);
        Set<Long> customerIds = customerRepository.findByPartnerIdOrderByIdAsc(partnerId).stream()
                .map(Customer::getId)
                .collect(Collectors.toSet());
        if (customerIds.isEmpty()) {
            return total;
        }
        for (AccountsReceivable receivable : receivableRepository.findAll()) {
            if (!ReceivableDescriptor.isOpen(receivable)
                    || !customerIds.contains(receivable.getSale().getClientId())) {
                continue;
            }
            Money balance = receivable.balance();
            if (!balance.currency().equals(currency)) {
                throw new DomainException("Hay cuentas por cobrar en " + balance.currency()
                        + " que no se pueden comparar con el límite de crédito en " + currency);
            }
            total = total.plus(balance);
        }
        return total;
    }
}
