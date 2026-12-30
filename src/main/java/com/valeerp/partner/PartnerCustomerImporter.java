package com.valeerp.partner;

import com.valeerp.kernel.Actor;
import com.valeerp.kernel.TimeProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Incorpora fichas heredadas a Partner sin sobrescribir datos que Partner ya tiene. */
@Component
@Transactional
public class PartnerCustomerImporter {

    private final PartnerRepository partnerRepository;
    private final PartnerCustomerProfileRepository profileRepository;
    private final LocalPriceListRefRepository priceListRepository;
    private final PaymentTermRepository paymentTermRepository;
    private final PartnerCustomerService owner;
    private final TimeProvider timeProvider;

    public PartnerCustomerImporter(PartnerRepository partnerRepository,
                                   PartnerCustomerProfileRepository profileRepository,
                                   LocalPriceListRefRepository priceListRepository,
                                   PaymentTermRepository paymentTermRepository,
                                   PartnerCustomerService owner,
                                   TimeProvider timeProvider) {
        this.partnerRepository = partnerRepository;
        this.profileRepository = profileRepository;
        this.priceListRepository = priceListRepository;
        this.paymentTermRepository = paymentTermRepository;
        this.owner = owner;
        this.timeProvider = timeProvider;
    }

    public Long importCommercial(PartnerCustomerData data, Instant retiredAt, String retiredBy) {
        CustomerDocumentKind kind = CustomerDocumentKind.parseLegacy(data.documentKind(), data.documentNumber());
        if (kind == null) {
            kind = CustomerDocumentKind.NO_RUC;
        }
        String number = normalize(kind, data.documentNumber());
        Partner partner = retiredAt == null ? owner.findByDocument(kind, number).orElse(null) : null;
        if (partner == null) {
            partner = partnerRepository.save(Partner.registerCustomer(data.legalName(), data.tradeName(),
                    kind.documentType(), number, PartnerCustomerService.clipEmail(data.email()), null,
                    timeProvider.now()));
        } else {
            if (partner.getTradeName() == null && data.tradeName() != null) {
                partner.rename(partner.getName(), data.tradeName());
            }
            if (partner.getEmail() == null) {
                partner.changeContactChannels(PartnerCustomerService.clipEmail(data.email()), partner.getPhone());
            }
        }
        if (!profileRepository.existsById(partner.getId())) {
            PartnerCustomerProfile profile = PartnerCustomerProfile.of(partner.getId());
            profile.apply(data, kind, number, false);
            Long legacyPriceList = null;
            Long legacyTerm = null;
            if (partner.getPriceListRef() == null) {
                LocalPriceListRef ref = priceListRepository.findById(data.priceListId()).orElse(null);
                partner.assignPriceList(ref);
                legacyPriceList = ref == null ? data.priceListId() : null;
            }
            if (partner.getPaymentTerm() == null) {
                PaymentTerm term = paymentTermRepository.findById(data.paymentTermId()).orElse(null);
                partner.assignPaymentTerm(term);
                legacyTerm = term == null ? data.paymentTermId() : null;
            }
            profile.keepLegacyRefs(legacyPriceList, legacyTerm);
            profileRepository.save(profile);
            if (partner.primaryAddress() == null) {
                owner.setAddress(partner, profile.addressLine());
            }
        }
        return finish(partner, retiredAt, retiredBy);
    }

    public Long importOnline(String auth0Id, String email, String name, String documentType, String documentNumber,
                             String phone, String address, Instant retiredAt, String retiredBy) {
        CustomerDocumentKind kind = documentNumber == null || documentNumber.isBlank()
                ? null : CustomerDocumentKind.parseLegacy(documentType, documentNumber);
        if (kind == null && documentNumber != null && !documentNumber.isBlank()) {
            kind = infer(documentNumber.trim());
        }
        if (kind != null && kind.documentType() == null) {
            kind = null;
        }
        String number = kind == null ? null : normalize(kind, documentNumber);
        Partner partner = retiredAt == null ? owner.findByDocument(kind, number).orElse(null) : null;
        if (partner == null) {
            partner = partnerRepository.save(Partner.registerCustomer(PartnerCustomerService.displayName(name, email),
                    null, kind == null ? null : kind.documentType(), number,
                    PartnerCustomerService.clipEmail(email), PartnerCustomerService.clipPhone(phone),
                    timeProvider.now()));
        } else {
            partner.changeContactChannels(
                    partner.getEmail() != null ? partner.getEmail() : PartnerCustomerService.clipEmail(email),
                    partner.getPhone() != null ? partner.getPhone() : PartnerCustomerService.clipPhone(phone));
        }
        if (partner.primaryAddress() == null) {
            owner.setAddress(partner, address);
        }
        owner.linkAccount(auth0Id, partner.getId());
        return finish(partner, retiredAt, retiredBy);
    }

    private Long finish(Partner partner, Instant retiredAt, String retiredBy) {
        if (retiredAt != null) {
            partner.archive(Actor.of(retiredBy), retiredAt);
        }
        return partnerRepository.save(partner).getId();
    }

    private static CustomerDocumentKind infer(String number) {
        if (number.matches(DocumentRuleCatalog.RUC_PATTERN)) {
            return CustomerDocumentKind.of(DocumentType.RUC, number);
        }
        return number.matches(DocumentRuleCatalog.DNI_PATTERN) ? CustomerDocumentKind.DNI : null;
    }

    private static String normalize(CustomerDocumentKind kind, String raw) {
        String value = kind.documentType() == null ? raw : DocumentFormatPolicy.normalize(kind.documentType(), raw);
        return PartnerCustomerPolicy.clip(value, PartnerCustomerPolicy.DOCUMENT_LENGTH);
    }
}
