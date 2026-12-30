package com.valeerp.customer;

import com.valeerp.kernel.Actor;
import com.valeerp.partner.Partner;
import com.valeerp.partner.PartnerAddress;
import com.valeerp.partner.PartnerChanged;
import com.valeerp.partner.PartnerType;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;

/** Mantiene la proyección {@code customers} alineada con su Partner. */
@Component
public class CustomerProjection {

    private final CustomerRepository customerRepository;

    public CustomerProjection(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @EventListener
    public void on(PartnerChanged event) {
        sync(event.partner(), event.auth0Id());
    }

    public void sync(Partner partner, String auth0Id) {
        List<Customer> rows = customerRepository.findByPartnerIdOrderByIdAsc(partner.getId());
        if (partner.isRetired()) {
            rows.forEach(row -> {
                row.archive(Actor.of(partner.getDeletedBy()), partner.getDeletedAt());
                customerRepository.save(row);
            });
            return;
        }
        if (rows.isEmpty()) {
            if (partner.getPartnerType() != PartnerType.CUSTOMER && auth0Id == null) {
                return;
            }
            write(new Customer(), partner, auth0Id);
            return;
        }
        boolean accountMissing = auth0Id != null
                && rows.stream().noneMatch(row -> auth0Id.equals(row.getAuth0Id()));
        for (Customer row : rows) {
            String account = row.getAuth0Id();
            if (accountMissing && account == null) {
                account = auth0Id;
                accountMissing = false;
            }
            write(row, partner, account);
        }
        if (accountMissing) {
            write(new Customer(), partner, auth0Id);
        }
    }

    private void write(Customer row, Partner partner, String auth0Id) {
        PartnerAddress address = partner.primaryAddress();
        row.project(partner.getId(), auth0Id, partner.getEmail(), partner.getName(),
                partner.hasDocument() ? partner.getDocumentType().name() : null,
                partner.hasDocument() ? partner.getDocumentNumber() : null,
                partner.getPhone(), address == null ? null : address.getLine());
        customerRepository.save(row);
    }
}
