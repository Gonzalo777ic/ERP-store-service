package com.valeerp.kernel.audit;

import com.valeerp.kernel.Actors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class ChangeHistoryService {

    private final ChangeHistoryRepository repository;
    private final Clock clock;

    public ChangeHistoryService(ChangeHistoryRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public void record(ChangeHistoryEntry.EntityType type, Long entityId, ChangeHistoryEntry.Action action,
                       Map<String, String> before, Map<String, String> after) {
        List<FieldChange> changes = diff(before, after);
        if (changes.isEmpty() && action == ChangeHistoryEntry.Action.UPDATE) {
            return;
        }
        repository.save(ChangeHistoryEntry.record(type, entityId, action, Actors.current(), clock.instant(), changes));
    }

    @Transactional(readOnly = true)
    public List<HistoryView> history(ChangeHistoryEntry.EntityType type, Long entityId) {
        return repository.findByEntityTypeAndEntityIdOrderByOccurredAtDescIdDesc(type, entityId).stream()
                .map(HistoryView::from)
                .toList();
    }

    static List<FieldChange> diff(Map<String, String> before, Map<String, String> after) {
        Set<String> fields = new LinkedHashSet<>(before.keySet());
        fields.addAll(after.keySet());
        List<FieldChange> changes = new ArrayList<>();
        for (String field : fields) {
            String oldValue = before.get(field);
            String newValue = after.get(field);
            if (!Objects.equals(oldValue, newValue)) {
                changes.add(new FieldChange(field, oldValue, newValue));
            }
        }
        return changes;
    }

    public record HistoryView(Long id, String action, String actor, Instant occurredAt, List<ChangeView> changes) {

        static HistoryView from(ChangeHistoryEntry entry) {
            return new HistoryView(entry.getId(), entry.getAction().name(), entry.getActor(), entry.getOccurredAt(),
                    entry.getChanges().stream()
                            .map(change -> new ChangeView(change.getField(), change.getOldValue(), change.getNewValue()))
                            .toList());
        }
    }

    public record ChangeView(String field, String oldValue, String newValue) {
    }
}
