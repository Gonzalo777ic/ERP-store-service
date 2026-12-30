package com.valeerp.store.service.model;

import lombok.Getter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.company.CompanyOwnedMaster;
import org.hibernate.annotations.Filter;
import jakarta.persistence.*;


@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "legal_entities")
@Getter
public class LegalEntity extends CompanyOwnedMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "legal_name", nullable = false)
    private String legalName;

    @Column(name = "tax_id", nullable = false)
    private String taxId;

    @Column(name = "address")
    private String address;

    @Column(name = "email")
    private String email;

    @Column(name = "phone")
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false)
    private LegalEntityType type;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    @JsonIgnore
    private LegalEntity parent;

    public String getFullDescription() {
        return legalName + " - " + taxId;
    }

    protected LegalEntity() {
    }

    public static LegalEntity register(StoreMasterData.LegalEntityRequest request) {
        LegalEntity entity = new LegalEntity();
        entity.revise(request);
        return entity;
    }

    public void revise(StoreMasterData.LegalEntityRequest request) {
        legalName = request.legalName();
        taxId = request.taxId();
        address = request.address();
        email = request.email();
        phone = request.phone();
        type = request.type();
    }
}
