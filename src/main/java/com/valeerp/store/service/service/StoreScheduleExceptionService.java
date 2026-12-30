package com.valeerp.store.service.service;

import com.valeerp.kernel.DomainException;
import com.valeerp.store.service.model.StoreMasterData;
import com.valeerp.store.service.model.StoreScheduleException;
import com.valeerp.store.service.repository.StoreScheduleExceptionRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StoreScheduleExceptionService {

    private final StoreScheduleExceptionRepository repository;

    /**
     * Obtiene todas las excepciones futuras y presentes (desde HOY en adelante).
     * No suele ser útil traer feriados de hace 3 años.
     */
    public List<StoreScheduleException> getUpcomingExceptions() {
        return repository.findByDateGreaterThanEqualOrderByDateAsc(LocalDate.now());
    }
    /**
     * Crea una nueva excepción (Feriado u Horario Especial).
     */
    @Transactional
    public StoreScheduleException create(StoreMasterData.ScheduleExceptionRequest request) {
        if (request.date() == null) {
            throw new DomainException("La fecha de la excepción es obligatoria");
        }
        if (request.date().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("No se pueden crear excepciones para fechas pasadas.");
        }

        if (repository.existsByDate(request.date())) {
            throw new IllegalArgumentException("Ya existe una configuración especial para la fecha " + request.date());
        }

        return repository.save(StoreScheduleException.schedule(request));
    }
    /**
     * Actualizar una excepción existente.
     */
    @Transactional
    public StoreScheduleException update(Long id, StoreMasterData.ScheduleExceptionRequest request) {
        StoreScheduleException existing = repository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Excepción no encontrada con ID: " + id));

        existing.revise(request);

        return repository.save(existing);
    }

    @Transactional
    public void retire(Long id) {
        StoreScheduleException exception = repository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Excepción no encontrada"));
        exception.retire(com.valeerp.kernel.Actors.current(), java.time.Instant.now());
        repository.save(exception);
    }


}