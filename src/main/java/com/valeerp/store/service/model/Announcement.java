package com.valeerp.store.service.model;

import lombok.Getter;
import com.valeerp.kernel.DomainException;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.valeerp.kernel.company.CompanyOwnedMaster;
import jakarta.persistence.*;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;

@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "announcements")
@SQLRestriction("deleted_at IS NULL")
@Getter
public class Announcement extends CompanyOwnedMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AnnouncementType type;

    private LocalDateTime startDate;
    private LocalDateTime endDate;

    @JsonProperty("isActive")
    @Column(name = "is_active")
    private boolean isActive;

    private String targetAudience;

    protected Announcement() {
    }

    public static Announcement publish(StoreMasterData.AnnouncementRequest request) {
        Announcement announcement = new Announcement();
        announcement.revise(request);
        return announcement;
    }

    public void revise(StoreMasterData.AnnouncementRequest request) {
        if (request.startDate() != null && request.endDate() != null && request.startDate().isAfter(request.endDate())) {
            throw new DomainException("La fecha de inicio no puede ser posterior a la fecha de fin");
        }
        title = request.title();
        content = request.content();
        type = request.type();
        startDate = request.startDate();
        endDate = request.endDate();
        isActive = request.isActive();
        targetAudience = request.targetAudience();
    }

    public void toggleActive() {
        isActive = !isActive;
    }
}
