package com.valeerp.collaboration;

import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.error.ApiProblemException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Filter(name = CompanyContext.FILTER)
@SQLRestriction("deleted_at IS NULL")
@Table(name = "collaboration_comments", indexes = @Index(name = "idx_collaboration_comments_target",
        columnList = "company_id, entity_type, entity_id"))
public class Comment extends CollaborationEntry {

    public static final int TEXT_MAX = 4000;

    @Column(nullable = false, length = TEXT_MAX, updatable = false)
    private String text;

    protected Comment() {
    }

    private Comment(CollaborationTarget type, Long entityId, String text) {
        super(type, entityId);
        this.text = text;
    }

    public static Comment write(CollaborationTarget type, Long entityId, String text, int maxLength) {
        if (text == null || text.isBlank()) {
            throw ApiProblemException.invalid("El comentario no puede estar vacío");
        }
        String value = text.trim();
        int limit = Math.min(maxLength, TEXT_MAX);
        if (value.length() > limit) {
            throw ApiProblemException.invalid("El comentario supera los " + limit + " caracteres");
        }
        return new Comment(type, entityId, value);
    }

    public String getText() {
        return text;
    }
}
