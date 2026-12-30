package com.valeerp.demo;

import com.valeerp.accounting.JournalKind;
import com.valeerp.accounting.JournalService;
import com.valeerp.demo.DemoScenarioData.Customer;
import com.valeerp.kernel.DomainException;
import com.valeerp.partner.AddressKind;
import com.valeerp.partner.Partner;
import com.valeerp.partner.PartnerAddressRequest;
import com.valeerp.partner.PartnerCommercialRequest;
import com.valeerp.partner.PartnerCreateRequest;
import com.valeerp.partner.PartnerRepository;
import com.valeerp.partner.PartnerService;
import com.valeerp.partner.PartnerType;
import com.valeerp.partner.PaymentTerm;
import com.valeerp.partner.PaymentTermRequest;
import com.valeerp.partner.PaymentTermService;
import com.valeerp.treasury.CashRegister;
import com.valeerp.treasury.CashRegisterCreateRequest;
import com.valeerp.treasury.CashRegisterRepository;
import com.valeerp.treasury.CashRegisterService;
import com.valeerp.treasury.TreasuryPolicy;
import com.valeerp.treasury.branch.CashRegisterBranchService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Caja y clientes del escenario de demostración. */
@Component
@ConditionalOnProperty(name = CommercialDemoSeeder.ENABLED, havingValue = "true")
class DemoMasters {

    private final CashRegisterService cashRegisters;
    private final CashRegisterRepository cashRegisterRepository;
    private final CashRegisterBranchService registerBranches;
    private final JournalService journals;
    private final PartnerService partners;
    private final PartnerRepository partnerRepository;
    private final PaymentTermService paymentTerms;

    DemoMasters(CashRegisterService cashRegisters, CashRegisterRepository cashRegisterRepository,
                CashRegisterBranchService registerBranches, JournalService journals, PartnerService partners,
                PartnerRepository partnerRepository, PaymentTermService paymentTerms) {
        this.cashRegisters = cashRegisters;
        this.cashRegisterRepository = cashRegisterRepository;
        this.registerBranches = registerBranches;
        this.journals = journals;
        this.partners = partners;
        this.partnerRepository = partnerRepository;
        this.paymentTerms = paymentTerms;
    }

    /** Devuelve el id de partner de cada cliente por número de documento. */
    @Transactional
    public Map<String, Long> ensure(Long companyId, Long branchId) {
        cashRegister(companyId, branchId);
        Long creditTermId = creditTerm();
        Map<String, Long> customers = new HashMap<>();
        for (DemoScenarioData.Sale sale : DemoScenarioData.SALES) {
            customers.put(sale.customer().document(), customer(sale.customer(), creditTermId));
        }
        return Map.copyOf(customers);
    }

    private void cashRegister(Long companyId, Long branchId) {
        CashRegister register = cashRegisterRepository
                .findByCompanyIdAndCode(companyId, DemoScenarioData.CASH_REGISTER_CODE)
                .orElseGet(() -> cashRegisters.create(new CashRegisterCreateRequest(companyId,
                        DemoScenarioData.CASH_REGISTER_CODE, DemoScenarioData.CASH_REGISTER_NAME,
                        journals.ensureJournal(companyId, JournalKind.CASH).getId(),
                        TreasuryPolicy.DEFAULT_CURRENCY.code())));
        if (!Objects.equals(register.getBranchId(), branchId)) {
            registerBranches.assign(register.getId(), branchId);
        }
    }

    private Long creditTerm() {
        return paymentTerms.list().stream()
                .filter(term -> DemoScenarioData.CREDIT_TERM_CODE.equals(term.getCode()))
                .map(PaymentTerm::getId)
                .findAny()
                .orElseGet(() -> paymentTerms.create(new PaymentTermRequest(DemoScenarioData.CREDIT_TERM_CODE,
                        DemoScenarioData.CREDIT_TERM_NAME, DemoScenarioData.CREDIT_DAYS, null)).getId());
    }

    private Long customer(Customer customer, Long creditTermId) {
        Partner existing = partnerRepository
                .findByDocumentTypeAndDocumentNumber(customer.documentType(), customer.document()).orElse(null);
        if (existing != null) {
            if (existing.getPartnerType() != PartnerType.CUSTOMER) {
                throw new DomainException("El documento " + customer.document() + " pertenece a otro tipo de partner");
            }
            return existing.getId();
        }
        PartnerAddressRequest address = new PartnerAddressRequest(AddressKind.SHIPPING.name(), customer.address(),
                DemoScenarioData.CITY, DemoScenarioData.CITY, null, DemoScenarioData.COUNTRY, true);
        Partner partner = partners.create(new PartnerCreateRequest(PartnerType.CUSTOMER.name(), customer.name(),
                null, customer.documentType().name(), customer.document(), customer.email(), customer.phone(),
                List.of(address), List.of(), List.of(DemoScenarioData.TAG)));
        if (customer.credit()) {
            partners.assignCommercial(partner.getId(),
                    new PartnerCommercialRequest(null, null, creditTermId, null, null, null));
        }
        return partner.getId();
    }
}
