package com.valeerp.collaboration;

import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.company.CompanyOwnedRecord;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Filter;

/** Contenido binario separado de los metadatos del adjunto. */
@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "collaboration_attachment_contents")
public class AttachmentContent extends CompanyOwnedRecord {

    @Id
    @Column(name = "attachment_id")
    private Long id;

    @Column(nullable = false, updatable = false, columnDefinition = "bytea")
    private byte[] data;

    protected AttachmentContent() {
    }

    public AttachmentContent(Long attachmentId, byte[] data) {
        this.id = attachmentId;
        this.data = data;
    }

    @Override
    public Long getId() {
        return id;
    }

    public byte[] getData() {
        return data;
    }
}
