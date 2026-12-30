package com.valeerp.kernel.audit;

import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.company.CompanyOwnedRecord;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import org.hibernate.annotations.Filter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Entrada inmutable del historial de cambios de un registro. */
@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "change_history", indexes = @Index(name = "change_history_entity_idx",
        columnList = "entity_type, entity_id, occurred_at"))
public class ChangeHistoryEntry extends CompanyOwnedRecord {

    public enum EntityType { CUSTOMER }

    public enum Action { CREATE, UPDATE, RETIRE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "entity_type", nullable = false, length = 40)
    private EntityType entityType;

    @Column(name = "entity_id", nullable = false)
    private Long entityId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Action action;

    @Column(nullable = false, length = 180)
    private String actor;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "change_history_fields", joinColumns = @JoinColumn(name = "entry_id"))
    @OrderColumn(name = "position")
    private List<FieldChange> changes = new ArrayList<>();

    protected ChangeHistoryEntry() {
    }

    public static ChangeHistoryEntry record(EntityType type, Long entityId, Action action, String actor,
                                            Instant occurredAt, List<FieldChange> changes) {
        ChangeHistoryEntry entry = new ChangeHistoryEntry();
        entry.entityType = type;
        entry.entityId = entityId;
        entry.action = action;
        entry.actor = actor;
        entry.occurredAt = occurredAt;
        entry.changes.addAll(changes);
        return entry;
    }

    @Override
    public Long getId() {
        return id;
    }

    public Action getAction() {
        return action;
    }

    public String getActor() {
        return actor;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public List<FieldChange> getChanges() {
        return List.copyOf(changes);
    }
}
