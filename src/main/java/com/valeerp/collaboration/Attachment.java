package com.valeerp.collaboration;

import com.valeerp.kernel.company.CompanyContext;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Filter(name = CompanyContext.FILTER)
@SQLRestriction("deleted_at IS NULL")
@Table(name = "collaboration_attachments", indexes = @Index(name = "idx_collaboration_attachments_target",
        columnList = "company_id, entity_type, entity_id"))
public class Attachment extends CollaborationEntry {

    static final int FILE_NAME_MAX = 255;
    static final int CONTENT_TYPE_MAX = 120;

    @Column(name = "file_name", nullable = false, length = FILE_NAME_MAX, updatable = false)
    private String fileName;

    @Column(name = "content_type", nullable = false, length = CONTENT_TYPE_MAX, updatable = false)
    private String contentType;

    @Column(name = "size_bytes", nullable = false, updatable = false)
    private long size;

    protected Attachment() {
    }

    private Attachment(CollaborationTarget type, Long entityId) {
        super(type, entityId);
    }

    public static Attachment of(CollaborationTarget type, Long entityId, String fileName, String contentType,
                                long size) {
        Attachment attachment = new Attachment(type, entityId);
        attachment.fileName = fileName;
        attachment.contentType = contentType;
        attachment.size = size;
        return attachment;
    }

    public String getFileName() {
        return fileName;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSize() {
        return size;
    }
}
