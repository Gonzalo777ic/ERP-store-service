package com.valeerp.store.service.controller;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.store.service.model.StoreMasterData;
import com.valeerp.store.service.model.StoreSchedule;
import com.valeerp.store.service.service.StoreScheduleService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/store/schedule")
@RequiredArgsConstructor
public class StoreScheduleController {

    private final StoreScheduleService service;

    @GetMapping
    public ResponseEntity<List<StoreSchedule>> getWeeklySchedule() {
        return ResponseEntity.ok(service.getAllSchedules());
    }


    @RequiresPermission(WritePermission.STORE_SCHEDULE_WRITE)

    @PutMapping("/{id}")
    public ResponseEntity<StoreSchedule> updateDaySchedule(
            @PathVariable Long id,
            @RequestBody StoreMasterData.ScheduleRequest schedule) {
        return ResponseEntity.ok(service.updateSchedule(id, schedule));
    }
}