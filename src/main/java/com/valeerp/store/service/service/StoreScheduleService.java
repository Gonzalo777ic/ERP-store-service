package com.valeerp.store.service.service;

import com.valeerp.kernel.error.ApiProblemException;
import com.valeerp.store.service.model.StoreMasterData;
import com.valeerp.store.service.model.StoreSchedule;
import com.valeerp.store.service.repository.StoreScheduleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StoreScheduleService {

    private static final LocalTime DEFAULT_OPENING = LocalTime.of(9, 0);
    private static final LocalTime DEFAULT_CLOSING = LocalTime.of(18, 0);

    private final StoreScheduleRepository repository;

    /** Devuelve el horario semanal de la compañía activa y lo inicializa si aún no existe. */
    @Transactional
    public List<StoreSchedule> getAllSchedules() {
        List<StoreSchedule> schedules = repository.findAll();
        if (schedules.isEmpty()) {
            schedules = repository.saveAll(Arrays.stream(DayOfWeek.values())
                    .map(day -> StoreSchedule.open(day, DEFAULT_OPENING, DEFAULT_CLOSING, day != DayOfWeek.SUNDAY))
                    .toList());
        }
        schedules.sort(Comparator.comparing(StoreSchedule::getDayOfWeek));
        return schedules;
    }

    @Transactional
    public StoreSchedule updateSchedule(Long id, StoreMasterData.ScheduleRequest request) {
        StoreSchedule schedule = repository.findById(id)
                .orElseThrow(() -> ApiProblemException.notFound("Horario no encontrado con ID: " + id));
        schedule.reschedule(request.isOpen(), request.openingTime(), request.closingTime());
        return repository.saveAndFlush(schedule);
    }
}
