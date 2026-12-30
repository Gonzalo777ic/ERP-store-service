package com.valeerp.store.service.model;

import lombok.Getter;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.company.CompanyOwnedMaster;
import jakarta.persistence.*;

@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "promotion_targets")
@Getter
public class PromotionTarget extends CompanyOwnedMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "promotion_id", nullable = false)
    private Long promotionId;
    @Column(name = "target_type", nullable = false)
    private String targetType;
    @Column(name = "target_id", nullable = false)
    private Long targetId;

    protected PromotionTarget() {
    }

    public static PromotionTarget of(Long promotionId, String targetType, Long targetId) {
        PromotionTarget target = new PromotionTarget();
        target.promotionId = promotionId;
        target.targetType = targetType;
        target.targetId = targetId;
        return target;
    }
}
