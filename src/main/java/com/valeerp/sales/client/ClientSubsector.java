package com.valeerp.sales.client;

import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.company.CompanyOwnedMaster;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "client_subsectors")
public class ClientSubsector extends CompanyOwnedMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sector_id", nullable = false)
    private Long sectorId;

    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    protected ClientSubsector() {
    }

    public static ClientSubsector open(Long sectorId, String code, String name) {
        if (sectorId == null) {
            throw new DomainException("El subsector exige un sector");
        }
        if (code == null || code.isBlank()) {
            throw new DomainException("El código de subsector es obligatorio");
        }
        if (name == null || name.isBlank()) {
            throw new DomainException("El nombre de subsector es obligatorio");
        }
        ClientSubsector row = new ClientSubsector();
        row.sectorId = sectorId;
        row.code = code.trim().toUpperCase();
        row.name = name.trim();
        return row;
    }

    public void rename(String name) {
        if (name == null || name.isBlank()) {
            throw new DomainException("El nombre de subsector es obligatorio");
        }
        this.name = name.trim();
    }

    public Long getId() {
        return id;
    }

    public Long getSectorId() {
        return sectorId;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }
}
