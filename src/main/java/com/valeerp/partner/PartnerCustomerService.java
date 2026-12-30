package com.valeerp.partner;

import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.TimeProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Casos de uso de la ficha unificada de cliente, propiedad de Partner. */
@Service
public class PartnerCustomerService {

    private final PartnerRepository partnerRepository;
    private final PartnerCustomerProfileRepository profileRepository;
    private final PartnerEcommerceAccountRepository accountRepository;
    private final LocalPriceListRefService priceListService;
    private final PaymentTermService paymentTermService;
    private final CustomerSectorCatalog sectorCatalog;
    private final PartnerDocumentPolicy documentPolicy;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher events;
    private final PartnerHistoryRecorder history;

    public PartnerCustomerService(PartnerRepository partnerRepository,
                                  PartnerCustomerProfileRepository profileRepository,
                                  PartnerEcommerceAccountRepository accountRepository,
                                  LocalPriceListRefService priceListService,
                                  PaymentTermService paymentTermService,
                                  CustomerSectorCatalog sectorCatalog,
                                  PartnerDocumentPolicy documentPolicy,
                                  TimeProvider timeProvider,
                                  ApplicationEventPublisher events,
                                  PartnerHistoryRecorder history) {
        this.history = history;
        this.partnerRepository = partnerRepository;
        this.profileRepository = profileRepository;
        this.accountRepository = accountRepository;
        this.priceListService = priceListService;
        this.paymentTermService = paymentTermService;
        this.sectorCatalog = sectorCatalog;
        this.documentPolicy = documentPolicy;
        this.timeProvider = timeProvider;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public Page<PartnerCustomerView> list(Pageable pageable) {
        Page<Partner> page = partnerRepository.findByPartnerType(PartnerType.CUSTOMER, pageable);
        Map<Long, PartnerCustomerProfile> profiles = profileRepository
                .findAllById(page.getContent().stream().map(Partner::getId).toList()).stream()
                .collect(Collectors.toMap(PartnerCustomerProfile::getPartnerId, Function.identity()));
        return page.map(partner -> PartnerCustomerView.of(partner, profiles.get(partner.getId())));
    }

    @Transactional(readOnly = true)
    public PartnerCustomerView get(Long id) {
        return view(require(id));
    }

    public PartnerCustomerView view(Partner partner) {
        return PartnerCustomerView.of(partner, profileRepository.findById(partner.getId()).orElse(null));
    }

    @Transactional
    public PartnerCustomerView create(PartnerCustomerData data) {
        CustomerDocumentKind kind = CustomerDocumentKind.require(data.documentKind(), data.documentNumber());
        String number = validateDocument(kind, data.documentNumber(), null);
        Partner partner = findByDocument(kind, number).orElse(null);
        if (partner != null && profileRepository.existsById(partner.getId())) {
            throw new DomainException("Ya existe un cliente con ese documento");
        }
        if (partner != null && partner.getPartnerType() != PartnerType.CUSTOMER) {
            throw new DomainException("Ya existe un partner con ese documento");
        }
        if (partner == null) {
            partner = partnerRepository.save(Partner.registerCustomer(data.legalName(), data.tradeName(),
                    kind.documentType(), number, data.email(), null, timeProvider.now()));
        }
        return write(history.track(partner), data, kind, number);
    }

    @Transactional
    public PartnerCustomerView update(Long id, PartnerCustomerData data) {
        Partner partner = editable(id);
        CustomerDocumentKind kind = CustomerDocumentKind.require(data.documentKind(), data.documentNumber());
        String number = validateDocument(kind, data.documentNumber(), partner);
        findByDocument(kind, number)
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw new DomainException("Ya existe un cliente con ese documento");
                });
        return write(partner, data, kind, number);
    }

    @Transactional
    public void retire(Long id) {
        Partner partner = editable(id);
        partner.archive(Actors.currentActor(), timeProvider.now());
        publish(partner, null);
    }

    /** Alta o actualización desde el canal de tienda en línea. */
    @Transactional
    public Partner registerOnline(String auth0Id, String email, String name, IdentityDocument document,
                                  String phone, String address) {
        Partner partner = onlinePartner(auth0Id).map(history::track).orElse(null);
        if (partner == null && document != null
                && partnerRepository.existsByDocumentTypeAndDocumentNumber(document.type(), document.number())) {
            throw new DomainException("Ya existe un cliente con ese documento");
        }
        if (partner == null) {
            partner = partnerRepository.save(Partner.registerCustomer(displayName(name, email), null,
                    document == null ? null : document.type(), document == null ? null : document.number(),
                    clipEmail(email), clipPhone(phone), timeProvider.now()));
        } else if (profileRepository.existsById(partner.getId())) {
            throw new DomainException("La ficha de este cliente se administra desde el ERP");
        } else {
            partner.rename(displayName(name, email), partner.getTradeName());
            partner.changeContactChannels(clipEmail(email), clipPhone(phone));
            if (document != null) {
                Partner current = partner;
                partnerRepository.findByDocumentTypeAndDocumentNumber(document.type(), document.number())
                        .filter(other -> !other.getId().equals(current.getId()))
                        .ifPresent(other -> {
                            throw new DomainException("Ya existe un cliente con ese documento");
                        });
                partner.changeDocument(document.type(), document.number());
            }
        }
        setAddress(partner, address);
        linkAccount(auth0Id, partner.getId());
        return publish(partner, auth0Id);
    }

    @Transactional
    public Partner rememberOnline(String auth0Id, String email, String name, String address) {
        Partner partner = onlinePartner(auth0Id).map(history::track).orElseGet(() -> partnerRepository.save(Partner.registerCustomer(
                displayName(name, email), null, null, null, clipEmail(email), null, timeProvider.now())));
        if (!profileRepository.existsById(partner.getId())) {
            if (name != null && !name.isBlank()) {
                partner.rename(displayName(name, email), partner.getTradeName());
            }
            setAddress(partner, address);
        } else if (partner.primaryAddress() == null) {
            setAddress(partner, address);
        }
        linkAccount(auth0Id, partner.getId());
        return publish(partner, auth0Id);
    }

    @Transactional
    public Partner ensureOnline(String auth0Id, String email, String name) {
        return onlinePartner(auth0Id).orElseGet(() -> rememberOnline(auth0Id, email, name, null));
    }

    public Optional<Partner> onlinePartner(String auth0Id) {
        if (auth0Id == null || auth0Id.isBlank()) {
            return Optional.empty();
        }
        return accountRepository.findByAuth0Id(auth0Id).flatMap(account -> partnerRepository.findById(account.getPartnerId()));
    }

    void linkAccount(String auth0Id, Long partnerId) {
        if (auth0Id == null || auth0Id.isBlank()) {
            return;
        }
        PartnerEcommerceAccount account = accountRepository.findByAuth0Id(auth0Id)
                .orElseGet(() -> PartnerEcommerceAccount.link(auth0Id, partnerId));
        account.relink(partnerId);
        accountRepository.save(account);
    }

    void setAddress(Partner partner, String address) {
        String line = PartnerCustomerPolicy.clip(address, PartnerCustomerPolicy.ADDRESS_LENGTH);
        if (line == null) {
            return;
        }
        PartnerAddress current = partner.primaryAddress();
        if (current == null) {
            partner.addAddress(AddressKind.OTHER, line, null, null, null, null, true);
            return;
        }
        current.markPrimary(true);
        current.changeLine(line);
    }

    Optional<Partner> findByDocument(CustomerDocumentKind kind, String number) {
        if (kind == null || number == null) {
            return Optional.empty();
        }
        if (kind.documentType() != null) {
            return partnerRepository.findByDocumentTypeAndDocumentNumber(kind.documentType(), number);
        }
        return profileRepository.findByDocumentKindAndAlternateDocument(kind, number).stream()
                .map(profile -> partnerRepository.findById(profile.getPartnerId()))
                .flatMap(Optional::stream)
                .findFirst();
    }

    private PartnerCustomerView write(Partner partner, PartnerCustomerData data, CustomerDocumentKind kind,
                                      String number) {
        if (data.priceListId() == null) {
            throw new DomainException("La lista de precios es obligatoria");
        }
        if (data.paymentTermId() == null) {
            throw new DomainException("La forma de pago es obligatoria");
        }
        sectorCatalog.requireSector(data.sectorId(), data.subsectorId());
        partner.rename(data.legalName(), data.tradeName());
        if (kind.documentType() != null) {
            partner.changeDocument(kind.documentType(), number);
        } else if (partner.hasDocument()) {
            throw new DomainException("El cliente ya tiene un documento registrado; no puede cambiarse a "
                    + kind.label());
        }
        partner.changeContactChannels(data.email(), partner.getPhone());
        partner.assignPriceList(priceListService.require(data.priceListId()));
        partner.assignPaymentTerm(paymentTermService.require(data.paymentTermId()));
        PartnerCustomerProfile profile = profileRepository.findById(partner.getId())
                .orElseGet(() -> PartnerCustomerProfile.of(partner.getId()));
        profile.apply(data, kind, number);
        profileRepository.save(profile);
        setAddress(partner, profile.addressLine());
        return PartnerCustomerView.of(publish(partner, null), profile);
    }

    private String validateDocument(CustomerDocumentKind kind, String raw, Partner current) {
        if (raw == null || raw.isBlank()) {
            throw new DomainException("El número de documento es obligatorio");
        }
        if (kind.documentType() == null) {
            return raw.trim();
        }
        String normalized = DocumentFormatPolicy.normalize(kind.documentType(), raw);
        if (current != null && current.getDocumentType() == kind.documentType()
                && Objects.equals(current.getDocumentNumber(), normalized)) {
            return normalized;
        }
        return documentPolicy.require(kind.documentType(), raw).number();
    }

    private Partner publish(Partner partner, String auth0Id) {
        Partner saved = partnerRepository.saveAndFlush(partner);
        events.publishEvent(new PartnerChanged(saved, auth0Id));
        return saved;
    }

    private Partner editable(Long id) {
        return history.track(require(id));
    }

    private Partner require(Long id) {
        return partnerRepository.findById(id)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Cliente no encontrado"));
    }

    static String displayName(String name, String email) {
        String value = PartnerCustomerPolicy.clip(name, PartnerCustomerPolicy.NAME_LENGTH);
        return value != null ? value : PartnerCustomerPolicy.clip(email, PartnerCustomerPolicy.NAME_LENGTH);
    }

    static String clipEmail(String email) {
        return PartnerCustomerPolicy.clip(email, PartnerCustomerPolicy.EMAIL_LENGTH);
    }

    static String clipPhone(String phone) {
        return PartnerCustomerPolicy.clip(phone, PartnerCustomerPolicy.PHONE_LENGTH);
    }
}
