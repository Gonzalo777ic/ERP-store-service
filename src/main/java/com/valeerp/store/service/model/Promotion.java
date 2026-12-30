package com.valeerp.store.service.model;

import lombok.Getter;
import com.valeerp.kernel.DomainException;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.company.CompanyOwnedMaster;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "promotions")
@Getter
public class Promotion extends CompanyOwnedMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;
    @Column(nullable = false)
    private String type;
    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal discountValue;

    @Column(nullable = false)
    private LocalDateTime startDate;

    @Column(nullable = false)
    private LocalDateTime endDate;

    @Column(nullable = false)
    private Boolean isActive = true;
    @Column(nullable = false)
    private String appliesTo;

    protected Promotion() {
    }

    public static Promotion create(StoreMasterData.PromotionRequest request) {
        Promotion promotion = new Promotion();
        promotion.revise(request);
        return promotion;
    }

    public void revise(StoreMasterData.PromotionRequest request) {
        if (request.startDate() == null || request.endDate() == null || request.startDate().isAfter(request.endDate())) {
            throw new DomainException("El rango de fechas de la promoción no es válido");
        }
        if (request.discountValue() == null || request.discountValue().signum() < 0) {
            throw new DomainException("El descuento de la promoción no es válido");
        }
        name = request.name();
        type = request.type();
        discountValue = request.discountValue();
        startDate = request.startDate();
        endDate = request.endDate();
        isActive = request.isActive() == null || request.isActive();
        appliesTo = request.appliesTo();
    }
}
