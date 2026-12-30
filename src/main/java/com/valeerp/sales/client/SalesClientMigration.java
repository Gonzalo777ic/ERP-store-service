package com.valeerp.sales.client;

import com.valeerp.customer.LegacyCustomerSource;
import com.valeerp.partner.Partner;
import com.valeerp.partner.PartnerCustomerImporter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class SalesClientMigration implements LegacyCustomerSource {

    private final SalesClientRepository clientRepository;
    private final PartnerCustomerImporter importer;
    private final SalesClientProjection projection;

    public SalesClientMigration(SalesClientRepository clientRepository, PartnerCustomerImporter importer,
                                SalesClientProjection projection) {
        this.clientRepository = clientRepository;
        this.importer = importer;
        this.projection = projection;
    }

    @Override
    @Transactional
    public int migrate() {
        List<SalesClient> active = clientRepository.findByPartnerIdIsNullOrderByIdAsc();
        List<SalesClient> retired = clientRepository.findRetiredUnlinked();
        active.forEach(this::link);
        retired.forEach(this::link);
        return active.size() + retired.size();
    }

    @Override
    public void refresh(Partner partner) {
        projection.sync(partner);
    }

    private void link(SalesClient client) {
        client.link(importer.importCommercial(client.toData(), client.getDeletedAt(), client.getDeletedBy()));
        clientRepository.save(client);
    }
}
