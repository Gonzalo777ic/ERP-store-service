package com.valeerp.sales.client;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.TimeProvider;
import com.valeerp.partner.LocalPriceListRefService;
import com.valeerp.sales.client.SalesClientDtos.Response;
import com.valeerp.sales.client.SalesClientDtos.WriteRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SalesClientService {

    private final SalesClientRepository clientRepository;
    private final ClientSectorService sectorService;
    private final LocalPriceListRefService priceListRefService;
    private final TimeProvider timeProvider;

    public SalesClientService(SalesClientRepository clientRepository,
                              ClientSectorService sectorService,
                              LocalPriceListRefService priceListRefService,
                              TimeProvider timeProvider) {
        this.clientRepository = clientRepository;
        this.sectorService = sectorService;
        this.priceListRefService = priceListRefService;
        this.timeProvider = timeProvider;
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
        validateRefs(request);
        clientRepository.findByDocumentNumberAndDeletedAtIsNull(request.documentNumber())
                .ifPresent(existing -> {
                    throw new DomainException("Ya existe un cliente con ese documento");
                });
        return Response.from(clientRepository.save(SalesClient.register(request.toWrite())));
    }

    @Transactional
    public Response update(Long id, WriteRequest request) {
        SalesClient client = requireActive(id);
        validateRefs(request);
        client.rewrite(request.toWrite());
        return Response.from(clientRepository.save(client));
    }

    @Transactional
    public void retire(Long id) {
        SalesClient client = requireActive(id);
        client.archive(timeProvider.now());
        clientRepository.save(client);
    }

    private void validateRefs(WriteRequest request) {
        sectorService.requireSector(request.sectorId());
        var subsector = sectorService.requireSubsector(request.subsectorId());
        if (!subsector.getSectorId().equals(request.sectorId())) {
            throw new DomainException("El subsector no pertenece al sector elegido");
        }
        priceListRefService.require(request.priceListId());
        if (request.paymentTermId() == null) {
            throw new DomainException("La forma de pago es obligatoria");
        }
    }

    private SalesClient requireActive(Long id) {
        return clientRepository.findById(id)
                .filter(client -> !client.isRetired())
                .orElseThrow(() -> new DomainException("Cliente no encontrado"));
    }
}
