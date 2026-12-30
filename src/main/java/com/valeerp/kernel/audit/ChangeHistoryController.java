package com.valeerp.kernel.audit;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/audit/history")
public class ChangeHistoryController {

    private final ChangeHistoryService service;

    public ChangeHistoryController(ChangeHistoryService service) {
        this.service = service;
    }

    @GetMapping("/{entityType}/{entityId}")
    public List<ChangeHistoryService.HistoryView> history(@PathVariable ChangeHistoryEntry.EntityType entityType,
                                                          @PathVariable Long entityId) {
        return service.history(entityType, entityId);
    }
}
