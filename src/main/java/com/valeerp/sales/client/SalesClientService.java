package com.valeerp.sales.client;

import com.valeerp.kernel.DomainException;
import com.valeerp.partner.PartnerCustomerService;
import com.valeerp.partner.PartnerCustomerView;
import com.valeerp.sales.client.SalesClientDtos.Response;
import com.valeerp.sales.client.SalesClientDtos.WriteRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Fachada de compatibilidad: lee la proyección y escribe en Partner. */
@Service
public class SalesClientService {

    private final SalesClientRepository clientRepository;
    private final PartnerCustomerService owner;

    public SalesClientService(SalesClientRepository clientRepository, PartnerCustomerService owner) {
        this.clientRepository = clientRepository;
        this.owner = owner;
    }

    @Transactional(readOnly = true)
    public List<Response> list() {
        return clientRepository.findByDeletedAtIsNullOrderByLegalNameAsc().stream()
                .map(Response::from).toList();
    }

    @Transactional(readOnly = true)
    public Response get(Long id) {
        return Response.from(requireActive(id));
    }

    @Transactional
    public Response create(WriteRequest request) {
        PartnerCustomerView created = owner.create(request.toData());
        return clientRepository.findByPartnerIdOrderByIdAsc(created.id()).stream().findFirst()
                .map(Response::from)
                .orElseThrow(() -> new DomainException("No se pudo proyectar el cliente"));
    }

    @Transactional
    public Response update(Long id, WriteRequest request) {
        SalesClient client = requireActive(id);
        owner.update(client.getPartnerId(), request.toData());
        return Response.from(client);
    }

    @Transactional
    public void retire(Long id) {
        owner.retire(requireActive(id).getPartnerId());
    }

    private SalesClient requireActive(Long id) {
        return clientRepository.findById(id)
                .filter(client -> !client.isRetired())
                .orElseThrow(() -> new DomainException("Cliente no encontrado"));
    }
}
