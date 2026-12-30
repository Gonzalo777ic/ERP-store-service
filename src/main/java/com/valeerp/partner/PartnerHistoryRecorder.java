package com.valeerp.partner;

import com.valeerp.kernel.audit.ChangeHistoryEntry;
import com.valeerp.kernel.audit.ChangeHistoryService;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.Map;

/** Registra el historial de cambios de los partners. */
@Component
public class PartnerHistoryRecorder {

    private final ChangeHistoryService history;
    private final PartnerCustomerProfileRepository profiles;

    public PartnerHistoryRecorder(ChangeHistoryService history, PartnerCustomerProfileRepository profiles) {
        this.history = history;
        this.profiles = profiles;
    }

    /** Guarda el estado previo antes de modificar un partner existente. */
    public Partner track(Partner partner) {
        if (partner.getId() != null && !partner.isNewlyCreated() && partner.changeBaseline() == null) {
            partner.rememberBaseline(snapshot(partner));
        }
        return partner;
    }

    @EventListener
    public void on(PartnerChanged event) {
        Partner partner = event.partner();
        Map<String, String> after = snapshot(partner);
        if (partner.isNewlyCreated()) {
            history.record(ChangeHistoryEntry.EntityType.CUSTOMER, partner.getId(),
                    ChangeHistoryEntry.Action.CREATE, Map.of(), after);
        } else if (partner.changeBaseline() != null) {
            ChangeHistoryEntry.Action action = partner.isRetired()
                    ? ChangeHistoryEntry.Action.RETIRE : ChangeHistoryEntry.Action.UPDATE;
            history.record(ChangeHistoryEntry.EntityType.CUSTOMER, partner.getId(), action,
                    partner.changeBaseline(), after);
        }
        partner.rememberBaseline(after);
    }

    private Map<String, String> snapshot(Partner partner) {
        return PartnerSnapshot.of(partner, profiles.findById(partner.getId()).orElse(null));
    }
}
