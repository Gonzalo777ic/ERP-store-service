package com.valeerp.sales.client;

import com.valeerp.partner.Partner;
import com.valeerp.partner.PartnerChanged;
import com.valeerp.partner.PartnerCustomerProfileRepository;
import com.valeerp.partner.PartnerCustomerView;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;

/** Mantiene la proyección {@code sales_clients} alineada con su Partner. */
@Component
public class SalesClientProjection {

    private final SalesClientRepository clientRepository;
    private final PartnerCustomerProfileRepository profileRepository;

    public SalesClientProjection(SalesClientRepository clientRepository,
                                 PartnerCustomerProfileRepository profileRepository) {
        this.clientRepository = clientRepository;
        this.profileRepository = profileRepository;
    }

    @EventListener
    public void on(PartnerChanged event) {
        sync(event.partner());
    }

    public void sync(Partner partner) {
        List<SalesClient> rows = clientRepository.findByPartnerIdOrderByIdAsc(partner.getId());
        if (partner.isRetired()) {
            rows.forEach(row -> {
                row.archive(partner.getDeletedBy(), partner.getDeletedAt());
                clientRepository.save(row);
            });
            return;
        }
        profileRepository.findById(partner.getId()).ifPresent(profile -> {
            PartnerCustomerView view = PartnerCustomerView.of(partner, profile);
            List<SalesClient> targets = rows.isEmpty() ? List.of(new SalesClient()) : rows;
            for (SalesClient row : targets) {
                row.project(view);
                clientRepository.save(row);
            }
        });
    }
}
