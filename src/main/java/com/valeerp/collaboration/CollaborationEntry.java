package com.valeerp.collaboration;

import com.valeerp.kernel.company.CompanyOwnedMaster;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;

/** Elemento de colaboración asociado a un documento. */
@MappedSuperclass
public abstract class CollaborationEntry extends CompanyOwnedMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "entity_type", nullable = false, length = 24, updatable = false)
    private CollaborationTarget entityType;

    @Column(name = "entity_id", nullable = false, updatable = false)
    private Long entityId;

    protected CollaborationEntry() {
    }

    protected CollaborationEntry(CollaborationTarget entityType, Long entityId) {
        this.entityType = entityType;
        this.entityId = entityId;
    }

    @Override
    public Long getId() {
        return id;
    }

    public CollaborationTarget getEntityType() {
        return entityType;
    }

    public Long getEntityId() {
        return entityId;
    }
}
