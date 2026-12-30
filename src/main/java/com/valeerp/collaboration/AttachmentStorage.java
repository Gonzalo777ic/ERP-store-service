package com.valeerp.collaboration;

import com.valeerp.kernel.error.ApiProblemException;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;

/** Guarda el contenido de los adjuntos en la base de datos. */
@Component
public class AttachmentStorage {

    private final EntityManager em;

    public AttachmentStorage(EntityManager em) {
        this.em = em;
    }

    public void store(Long attachmentId, byte[] data) {
        em.persist(new AttachmentContent(attachmentId, data));
    }

    public byte[] load(Long attachmentId) {
        AttachmentContent content = em.find(AttachmentContent.class, attachmentId);
        if (content == null) {
            throw ApiProblemException.notFound("Contenido del adjunto no encontrado");
        }
        return content.getData();
    }
}
