package com.valeerp.partner;

import com.valeerp.kernel.company.CompanyOwnedRecord;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Cuenta de la tienda en línea vinculada a un Partner cliente. */
@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "partner_ecommerce_accounts")
public class PartnerEcommerceAccount extends CompanyOwnedRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "auth0_id", nullable = false, unique = true)
    private String auth0Id;

    @Column(name = "partner_id", nullable = false)
    private Long partnerId;

    protected PartnerEcommerceAccount() {
    }

    static PartnerEcommerceAccount link(String auth0Id, Long partnerId) {
        PartnerEcommerceAccount account = new PartnerEcommerceAccount();
        account.auth0Id = auth0Id;
        account.partnerId = partnerId;
        return account;
    }

    void relink(Long partnerId) {
        this.partnerId = partnerId;
    }

    public String getAuth0Id() {
        return auth0Id;
    }

    public Long getPartnerId() {
        return partnerId;
    }

    @Override
    public Long getId() {
        return id;
    }
}
