package com.valeerp.customer;

import com.valeerp.partner.Partner;
import com.valeerp.partner.PartnerCustomerImporter;
import com.valeerp.partner.PartnerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

/**
 * Migra clientes heredados a Partner. Es idempotente: solo procesa filas sin partner_id
 * y nunca borra las filas de origen.
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
public class CustomerUnificationMigration implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CustomerUnificationMigration.class);

    private final TransactionTemplate transaction;
    private final CustomerRepository customerRepository;
    private final CustomerProjection projection;
    private final LegacyCustomerSource salesClients;
    private final PartnerCustomerImporter importer;
    private final PartnerRepository partnerRepository;

    public CustomerUnificationMigration(TransactionTemplate transaction,
                                        CustomerRepository customerRepository, CustomerProjection projection,
                                        LegacyCustomerSource salesClients, PartnerCustomerImporter importer,
                                        PartnerRepository partnerRepository) {
        this.transaction = transaction;
        this.customerRepository = customerRepository;
        this.projection = projection;
        this.salesClients = salesClients;
        this.importer = importer;
        this.partnerRepository = partnerRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        transaction.executeWithoutResult(status -> {
            int commercial = salesClients.migrate();
            List<Customer> active = customerRepository.findByPartnerIdIsNullOrderByIdAsc();
            List<Customer> retired = customerRepository.findRetiredUnlinked();
            active.forEach(this::link);
            retired.forEach(this::link);
            for (Partner partner : partnerRepository.findAll()) {
                projection.sync(partner, null);
                salesClients.refresh(partner);
            }
            if (commercial + active.size() + retired.size() > 0) {
                log.info("Clientes unificados en Partner: ventas={}, tienda={}", commercial,
                        active.size() + retired.size());
            }
        });
    }

    private void link(Customer customer) {
        customer.link(importer.importOnline(customer.getAuth0Id(), customer.getEmail(), customer.getFullName(),
                customer.getDocumentType(), customer.getDocumentNumber(), customer.getPhone(),
                customer.getAddress(), customer.getDeletedAt(), customer.getDeletedBy()));
        customerRepository.save(customer);
    }
}
