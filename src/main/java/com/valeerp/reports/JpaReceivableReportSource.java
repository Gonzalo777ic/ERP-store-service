package com.valeerp.reports;

import com.valeerp.receivable.ReceivableDescriptor;
import com.valeerp.store.service.model.AccountsReceivable;
import com.valeerp.store.service.model.Sale;
import com.valeerp.store.service.repository.AccountsReceivableRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Component
public class JpaReceivableReportSource implements ReceivableReportSource {

    private final AccountsReceivableRepository receivableRepository;
    private final ReceivableDescriptor descriptor;

    public JpaReceivableReportSource(AccountsReceivableRepository receivableRepository,
                                     ReceivableDescriptor descriptor) {
        this.receivableRepository = receivableRepository;
        this.descriptor = descriptor;
    }

    @Override
    @Transactional(readOnly = true)
    public List<OpenReceivable> openReceivables() {
        List<AccountsReceivable> open = receivableRepository.findAll().stream()
                .filter(ReceivableDescriptor::isOpen)
                .toList();
        Map<Long, String> names = descriptor.customerNames(open);
        return open.stream().map(receivable -> {
            Sale sale = receivable.getSale();
            String fiscal = ReceivableDescriptor.fiscalNumber(sale);
            return new OpenReceivable(
                    receivable.getId(),
                    fiscal != null ? fiscal : ReceivableDescriptor.number(receivable),
                    ReceivableDescriptor.customerName(sale, names),
                    ReceivableDescriptor.dueDate(receivable),
                    receivable.paidAmount(),
                    receivable.balance()
            );
        }).toList();
    }
}
