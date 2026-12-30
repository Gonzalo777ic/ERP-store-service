package com.valeerp.sales;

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

/** Cobertura de garantía asociada a un producto del catálogo. */
@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "sales_product_warranties")
public class ProductWarranty extends CompanyOwnedMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "product_name", nullable = false, length = 200)
    private String productName;

    @Column(name = "duration_months", nullable = false)
    private int durationMonths;

    @Column(length = 1000)
    private String terms;

    protected ProductWarranty() {
    }

    static ProductWarranty define(Long productId, String productName, Integer months, String terms) {
        ProductWarranty warranty = new ProductWarranty();
        warranty.productId = productId;
        warranty.productName = productName;
        warranty.change(months, terms);
        return warranty;
    }

    void change(Integer months, String terms) {
        if (months == null || months <= 0) {
            throw new DomainException("La duración de la garantía debe ser mayor que cero");
        }
        this.durationMonths = months;
        this.terms = terms == null || terms.isBlank() ? null : terms.trim();
    }

    public Long getId() {
        return id;
    }

    public Long getProductId() {
        return productId;
    }

    public String getProductName() {
        return productName;
    }

    public int getDurationMonths() {
        return durationMonths;
    }

    public String getTerms() {
        return terms;
    }
}
