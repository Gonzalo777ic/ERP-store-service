package com.valeerp.sales.client;

import com.valeerp.partner.LocalPriceListRef;
import com.valeerp.partner.LocalPriceListRefRepository;
import com.valeerp.partner.PartnerCustomerData;
import com.valeerp.partner.PartnerCustomerImporter;
import com.valeerp.partner.PartnerRepository;
import com.valeerp.partner.PaymentTerm;
import com.valeerp.partner.PaymentTermRepository;
import com.valeerp.sales.client.SalesClientSeedData.ClientDef;
import com.valeerp.sales.client.SalesClientSeedData.SectorDef;
import com.valeerp.sales.client.SalesClientSeedData.SubsectorDef;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

/**
 * Seed de sectores, subsectores y clientes de ventas.
 * Activar: {@code valeerp.sales.seed.enabled=true}.
 * Requiere listas de precio y formas de pago (partner seed).
 */
@Component
@Order(100)
@ConditionalOnProperty(prefix = "valeerp.sales.seed", name = "enabled", havingValue = "true")
public class SalesClientDemoSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SalesClientDemoSeeder.class);

    private final ClientSectorRepository sectorRepository;
    private final ClientSubsectorRepository subsectorRepository;
    private final SalesClientRepository clientRepository;
    private final PaymentTermRepository paymentTermRepository;
    private final LocalPriceListRefRepository priceListRefRepository;
    private final PartnerCustomerImporter importer;
    private final PartnerRepository partnerRepository;
    private final SalesClientProjection projection;

    public SalesClientDemoSeeder(ClientSectorRepository sectorRepository,
                                 ClientSubsectorRepository subsectorRepository,
                                 SalesClientRepository clientRepository,
                                 PaymentTermRepository paymentTermRepository,
                                 LocalPriceListRefRepository priceListRefRepository,
                                 PartnerCustomerImporter importer,
                                 PartnerRepository partnerRepository,
                                 SalesClientProjection projection) {
        this.importer = importer;
        this.partnerRepository = partnerRepository;
        this.projection = projection;
        this.sectorRepository = sectorRepository;
        this.subsectorRepository = subsectorRepository;
        this.clientRepository = clientRepository;
        this.paymentTermRepository = paymentTermRepository;
        this.priceListRefRepository = priceListRefRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Map<String, Long> paymentTerms = indexPaymentTerms();
        Map<String, Long> priceLists = indexPriceLists();
        if (paymentTerms.isEmpty() || priceLists.isEmpty()) {
            log.warn("SalesClientDemoSeeder omitido: falta partner seed (formas de pago / listas)");
            return;
        }
        Map<String, Long> sectors = seedSectors();
        Map<String, Long> subsectors = seedSubsectors(sectors);
        int created = 0;
        for (ClientDef def : SalesClientSeedData.clients()) {
            if (clientRepository.findByDocumentNumberAndDeletedAtIsNull(def.documentNumber()).isPresent()) {
                continue;
            }
            Long sectorId = sectors.get(def.sectorCode());
            Long subsectorId = subsectors.get(def.sectorCode() + "/" + def.subsectorCode());
            Long priceListId = priceLists.get(def.priceListCode());
            Long paymentTermId = paymentTerms.get(def.paymentTermCode());
            if (sectorId == null || subsectorId == null || priceListId == null || paymentTermId == null) {
                log.warn("Cliente {} omitido: faltan refs sector/sub/lista/pago", def.documentNumber());
                continue;
            }
            Long partnerId = importer.importCommercial(new PartnerCustomerData(
                    def.countryCode(),
                    def.documentKind(),
                    def.documentNumber(),
                    def.legalName(),
                    def.tradeName(),
                    def.paternalSurname(),
                    def.maternalSurname(),
                    null,
                    def.salespersonName(),
                    sectorId,
                    subsectorId,
                    priceListId,
                    def.orderType(),
                    def.email(),
                    def.code(),
                    def.currencyCode(),
                    paymentTermId,
                    def.commerceMethod(),
                    def.streetType(),
                    def.streetName(),
                    def.streetNumber(),
                    def.apartment(),
                    def.district(),
                    def.observations()
            ), null, null);
            partnerRepository.findById(partnerId).ifPresent(projection::sync);
            created++;
        }
        log.info("SalesClientDemoSeeder: sectores={}, subsectores={}, clientes nuevos={}",
                sectors.size(), subsectors.size(), created);
    }

    private Map<String, Long> seedSectors() {
        Map<String, Long> byCode = new HashMap<>();
        for (SectorDef def : SalesClientSeedData.sectors()) {
            ClientSector sector = sectorRepository.findByCodeIgnoreCaseAndDeletedAtIsNull(def.code())
                    .orElseGet(() -> sectorRepository.save(ClientSector.open(def.code(), def.name())));
            byCode.put(sector.getCode(), sector.getId());
        }
        return byCode;
    }

    private Map<String, Long> seedSubsectors(Map<String, Long> sectors) {
        Map<String, Long> byKey = new HashMap<>();
        for (SectorDef sectorDef : SalesClientSeedData.sectors()) {
            Long sectorId = sectors.get(sectorDef.code());
            if (sectorId == null) {
                continue;
            }
            for (SubsectorDef sub : sectorDef.subsectors()) {
                ClientSubsector saved = subsectorRepository
                        .findBySectorIdAndCodeIgnoreCaseAndDeletedAtIsNull(sectorId, sub.code())
                        .orElseGet(() -> subsectorRepository.save(
                                ClientSubsector.open(sectorId, sub.code(), sub.name())));
                byKey.put(sectorDef.code() + "/" + saved.getCode(), saved.getId());
            }
        }
        return byKey;
    }

    private Map<String, Long> indexPaymentTerms() {
        Map<String, Long> byCode = new HashMap<>();
        for (PaymentTerm term : paymentTermRepository.findAll()) {
            byCode.put(term.getCode(), term.getId());
        }
        return byCode;
    }

    private Map<String, Long> indexPriceLists() {
        Map<String, Long> byCode = new HashMap<>();
        for (LocalPriceListRef ref : priceListRefRepository.findAll()) {
            byCode.put(ref.getCode(), ref.getId());
        }
        return byCode;
    }
}
