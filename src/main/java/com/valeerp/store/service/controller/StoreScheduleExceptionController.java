package com.valeerp.store.service.controller;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.store.service.model.StoreMasterData;
import com.valeerp.store.service.model.StoreScheduleException;
import com.valeerp.store.service.service.StoreScheduleExceptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/store/schedule/exceptions")
@RequiredArgsConstructor
public class StoreScheduleExceptionController {

    private final StoreScheduleExceptionService service;

    @GetMapping
    public ResponseEntity<List<StoreScheduleException>> getUpcoming() {
        return ResponseEntity.ok(service.getUpcomingExceptions());
    }

    @RequiresPermission(WritePermission.STORE_SCHEDULE_CREATE)
    @PostMapping
    public ResponseEntity<StoreScheduleException> create(@RequestBody StoreMasterData.ScheduleExceptionRequest exception) {
        return ResponseEntity.ok(service.create(exception));
    }

    @RequiresPermission(WritePermission.STORE_SCHEDULE_WRITE)
    @PutMapping("/{id}")
    public ResponseEntity<StoreScheduleException> update(
            @PathVariable Long id,
            @RequestBody StoreMasterData.ScheduleExceptionRequest exception) {
        return ResponseEntity.ok(service.update(id, exception));
    }

    @RequiresPermission(WritePermission.STORE_SCHEDULE_UNLINK)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> retire(@PathVariable Long id) {
        service.retire(id);
        return ResponseEntity.noContent().build();
    }
}