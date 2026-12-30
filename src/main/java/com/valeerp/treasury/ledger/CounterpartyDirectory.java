package com.valeerp.treasury.ledger;

import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.customer.Customer;
import com.valeerp.customer.CustomerRepository;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.partner.Partner;
import com.valeerp.partner.PartnerRepository;
import com.valeerp.partner.PartnerType;
import com.valeerp.payable.AccountsPayable;
import com.valeerp.payable.AccountsPayableRepository;
import com.valeerp.store.service.model.AccountsReceivable;
import com.valeerp.store.service.model.AccountsReceivableStatus;
import com.valeerp.store.service.model.SaleStatus;
import com.valeerp.store.service.repository.AccountsReceivableRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Contrapartes del libro de tesorería: los clientes son los de las ventas (CxC)
 * y los proveedores son partners (CxP).
 */
@Component
public class CounterpartyDirectory {

    public record Counterparty(Long id, String name, String documentNumber) {
    }

    private final CustomerRepository customerRepository;
    private final PartnerRepository partnerRepository;
    private final AccountsReceivableRepository receivableRepository;
    private final AccountsPayableRepository payableRepository;

    public CounterpartyDirectory(CustomerRepository customerRepository, PartnerRepository partnerRepository,
                                 AccountsReceivableRepository receivableRepository,
                                 AccountsPayableRepository payableRepository) {
        this.customerRepository = customerRepository;
        this.partnerRepository = partnerRepository;
        this.receivableRepository = receivableRepository;
        this.payableRepository = payableRepository;
    }

    public void requireScope(Long companyId, CounterpartySide side) {
        if (companyId == null) {
            throw new DomainException("La compañía es obligatoria");
        }
        if (side == null) {
            throw new DomainException("Indica si se trata de clientes o proveedores");
        }
    }

    /** Las CxC pertenecen a la compañía activa. */
    public boolean hasLedger(Long companyId, CounterpartySide side) {
        return side == CounterpartySide.SUPPLIER || CompanyContext.current().equals(companyId);
    }

    @Transactional(readOnly = true)
    public LedgerReportDtos.Counterparties counterparties(Long companyId, CounterpartySide side) {
        requireScope(companyId, side);
        return new LedgerReportDtos.Counterparties(hasLedger(companyId, side), list(companyId, side));
    }

    private List<Counterparty> list(Long companyId, CounterpartySide side) {
        requireScope(companyId, side);
        if (!hasLedger(companyId, side)) {
            return List.of();
        }
        Map<Long, Counterparty> result = new LinkedHashMap<>();
        if (side == CounterpartySide.CUSTOMER) {
            for (Customer customer : customerRepository.findAll()) {
                if (!customer.isRetired()) {
                    result.put(customer.getId(), of(customer));
                }
            }
            List<Long> historical = receivableRepository.findDistinctClientIds().stream()
                    .filter(id -> !result.containsKey(id)).toList();
            if (!historical.isEmpty()) {
                customerRepository.findAllById(historical).forEach(c -> result.put(c.getId(), of(c)));
            }
        } else {
            for (Partner partner : partnerRepository.findByPartnerType(PartnerType.SUPPLIER, Pageable.unpaged())) {
                if (!partner.isRetired()) {
                    result.put(partner.getId(), of(partner));
                }
            }
            List<Long> historical = payableRepository.findDistinctPartnerIds(companyId).stream()
                    .filter(id -> !result.containsKey(id)).toList();
            if (!historical.isEmpty()) {
                partnerRepository.findAllById(historical).forEach(p -> result.put(p.getId(), of(p)));
            }
        }
        List<Counterparty> sorted = new ArrayList<>(result.values());
        sorted.sort(Comparator.comparing(Counterparty::name, String.CASE_INSENSITIVE_ORDER));
        return sorted;
    }

    public Counterparty require(CounterpartySide side, Long id) {
        if (id == null) {
            throw new DomainException("La contraparte es obligatoria");
        }
        if (side == CounterpartySide.CUSTOMER) {
            return customerRepository.findById(id).map(CounterpartyDirectory::of)
                    .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Cliente no encontrado"));
        }
        return partnerRepository.findById(id).map(CounterpartyDirectory::of)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Proveedor no encontrado"));
    }

    public Counterparty requireActive(CounterpartySide side, Long id) {
        Counterparty counterparty = require(side, id);
        if (side == CounterpartySide.CUSTOMER) {
            if (customerRepository.findById(id).map(Customer::isRetired).orElse(true)) {
                throw new DomainException("El cliente está dado de baja");
            }
        } else {
            Partner partner = partnerRepository.findById(id).orElseThrow();
            if (partner.isRetired() || partner.getPartnerType() != PartnerType.SUPPLIER) {
                throw new DomainException("Selecciona un proveedor vigente");
            }
        }
        return counterparty;
    }

    public Map<Long, String> names(CounterpartySide side, Collection<Long> ids) {
        Map<Long, String> names = new HashMap<>();
        if (ids.isEmpty()) {
            return names;
        }
        if (side == CounterpartySide.CUSTOMER) {
            customerRepository.findAllById(ids).forEach(c -> names.put(c.getId(), c.getFullName()));
        } else {
            partnerRepository.findNamesIncludingRetired(ids).forEach(p -> names.put(p.getId(), p.getName()));
        }
        return names;
    }

    public static String nameOf(CounterpartySide side, Map<Long, String> names, Long id) {
        if (id == null) {
            return side.label() + " sin identificar";
        }
        return names.getOrDefault(id, side.label() + " #" + id);
    }

    public List<AccountsReceivable> receivables(Long companyId, Long clientId) {
        if (!hasLedger(companyId, CounterpartySide.CUSTOMER)) {
            return List.of();
        }
        return receivableRepository.findByClientId(clientId).stream()
                .filter(CounterpartyDirectory::isLive)
                .toList();
    }

    public List<AccountsPayable> payables(Long companyId, Long partnerId) {
        return payableRepository.findByCompanyIdAndPartnerIdOrderByIssueDateAscIdAsc(companyId, partnerId);
    }

    public static boolean isLive(AccountsReceivable receivable) {
        return receivable.getStatus() != AccountsReceivableStatus.CANCELLED
                && receivable.getSale() != null
                && receivable.getSale().getStatus() != SaleStatus.CANCELADA;
    }

    private static Counterparty of(Customer customer) {
        return new Counterparty(customer.getId(), customer.getFullName(), customer.getDocumentNumber());
    }

    private static Counterparty of(Partner partner) {
        String trade = partner.getTradeName();
        return new Counterparty(partner.getId(), trade == null || trade.isBlank() ? partner.getName() : trade,
                partner.getDocumentNumber());
    }
}
