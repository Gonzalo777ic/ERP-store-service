package com.valeerp.customer;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.partner.IdentityDocument;
import com.valeerp.partner.Partner;
import com.valeerp.partner.PartnerCustomerService;
import com.valeerp.partner.PartnerDocumentPolicy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/** Fachada de compatibilidad: lee la proyección y escribe en Partner. */
@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final PartnerCustomerService owner;
    private final PartnerDocumentPolicy documentPolicy;

    public CustomerService(CustomerRepository customerRepository,
                           PartnerCustomerService owner,
                           PartnerDocumentPolicy documentPolicy) {
        this.customerRepository = customerRepository;
        this.owner = owner;
        this.documentPolicy = documentPolicy;
    }

    public Page<Customer> findAll(Pageable pageable) {
        return customerRepository.findAll(pageable);
    }

    public Customer require(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Cliente no encontrado"));
    }

    /** Proyección de cliente que las ventas y cuentas por cobrar usan para un partner. */
    public Customer requireForPartner(Long partnerId) {
        return customerRepository.findByPartnerIdOrderByIdAsc(partnerId).stream().findFirst()
                .orElseThrow(() -> new DomainException("El partner del pedido no está registrado como cliente"));
    }

    @Transactional
    public Customer register(CustomerProfileRequest profile) {
        if (profile.email() == null || profile.email().isBlank()) {
            throw new DomainException("El cliente exige un correo");
        }
        IdentityDocument document = documentPolicy.requireOptional(
                profile.documentType(), profile.documentNumber());
        Partner partner = owner.registerOnline(profile.auth0Id(), profile.email(), profile.fullName(),
                document, profile.phone(), profile.address());
        return projectionOf(partner, profile.auth0Id());
    }

    @Transactional
    public void retire(Long id) {
        owner.retire(require(id).getPartnerId());
    }

    public Optional<Customer> findByAuth(String auth0Id) {
        return customerRepository.findByAuth0Id(auth0Id);
    }

    @Transactional
    public Customer remember(String auth0Id, String email, String name, String address) {
        return projectionOf(owner.rememberOnline(auth0Id, email, name, address), auth0Id);
    }

    @Transactional
    public Customer ensure(String auth0Id, String email, String name) {
        return projectionOf(owner.ensureOnline(auth0Id, email, name), auth0Id);
    }

    private Customer projectionOf(Partner partner, String auth0Id) {
        if (auth0Id != null && !auth0Id.isBlank()) {
            return customerRepository.findByAuth0Id(auth0Id)
                    .orElseThrow(() -> new DomainException("No se pudo proyectar el cliente"));
        }
        return customerRepository.findByPartnerIdOrderByIdAsc(partner.getId()).stream().findFirst()
                .orElseThrow(() -> new DomainException("No se pudo proyectar el cliente"));
    }
}
