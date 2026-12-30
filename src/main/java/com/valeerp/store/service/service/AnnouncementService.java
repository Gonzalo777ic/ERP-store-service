package com.valeerp.store.service.service;

import com.valeerp.store.service.model.Announcement;
import com.valeerp.store.service.model.StoreMasterData;
import com.valeerp.store.service.repository.AnnouncementRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AnnouncementService {

    private final AnnouncementRepository repository;

    /**
     * Obtiene solo los anuncios que deben mostrarse actualmente al usuario.
     * Filtra por estado activo y rango de fechas vigente.
     */
    public List<Announcement> getActiveAnnouncements() {
        return repository.findActiveAnnouncements(LocalDateTime.now());
    }

    /**
     * Obtiene todos los anuncios (para el panel de administración).
     * Podrías ordenarlos por fecha de creación descendente si quisieras.
     */
    public List<Announcement> getAll() {
        return repository.findAll();
    }

    /**
     * Busca un anuncio por ID o lanza excepción si no existe.
     */
    public Announcement getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Anuncio no encontrado con ID: " + id));
    }

    /**
     * Crea un nuevo anuncio validando la coherencia de las fechas.
     */
    @Transactional
    public Announcement create(StoreMasterData.AnnouncementRequest request) {
        return repository.save(Announcement.publish(request));
    }

    /**
     * Actualiza un anuncio existente.
     */
    @Transactional
    public Announcement update(Long id, StoreMasterData.AnnouncementRequest request) {
        Announcement existing = getById(id);
        existing.revise(request);
        return repository.save(existing);
    }

    /**
     * Cambia el estado de activo/inactivo de un anuncio.
     */
    @Transactional
    public Announcement toggleActive(Long id) {
        Announcement announcement = getById(id);
        announcement.toggleActive();
        return repository.save(announcement);
    }

    /** Da de baja el anuncio y conserva su historial. */
    @Transactional
    public void retire(Long id) {
        Announcement announcement = repository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("No se puede dar de baja. Anuncio no encontrado con ID: " + id));
        announcement.retire(com.valeerp.kernel.Actors.current(), java.time.Instant.now());
        repository.save(announcement);
    }
}
