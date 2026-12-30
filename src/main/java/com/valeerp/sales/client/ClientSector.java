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
@Table(name = "client_sectors")
public class ClientSector extends CompanyOwnedMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    protected ClientSector() {
    }

    public static ClientSector open(String code, String name) {
        if (code == null || code.isBlank()) {
            throw new DomainException("El código de sector es obligatorio");
        }
        if (name == null || name.isBlank()) {
            throw new DomainException("El nombre de sector es obligatorio");
        }
        ClientSector sector = new ClientSector();
        sector.code = code.trim().toUpperCase();
        sector.name = name.trim();
        return sector;
    }

    public void rename(String name) {
        if (name == null || name.isBlank()) {
            throw new DomainException("El nombre de sector es obligatorio");
        }
        this.name = name.trim();
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }
}
