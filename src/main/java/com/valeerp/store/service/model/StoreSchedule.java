package com.valeerp.store.service.model;

import lombok.Getter;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;

import com.valeerp.kernel.company.CompanyOwnedMaster;
import java.time.DayOfWeek;
import java.time.LocalTime;

@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "store_schedules")
@Getter
public class StoreSchedule extends CompanyOwnedMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "day_of_week", nullable = false)
    private DayOfWeek dayOfWeek;

    @JsonFormat(pattern = "HH:mm")
    @Column(name = "opening_time")
    private LocalTime openingTime;

    @JsonFormat(pattern = "HH:mm")
    @Column(name = "closing_time")
    private LocalTime closingTime;

    @JsonProperty("isOpen")
    @Column(name = "is_open", nullable = false)
    private boolean isOpen;

    @PrePersist
    @PreUpdate
    private void validateHours() {
        if (isOpen && openingTime != null && closingTime != null) {
            if (closingTime.isBefore(openingTime)) {
                throw new IllegalArgumentException("La hora de cierre no puede ser anterior a la hora de apertura.");
            }
        }
    }

    protected StoreSchedule() {
    }

    public static StoreSchedule open(DayOfWeek day, LocalTime opening, LocalTime closing, boolean open) {
        StoreSchedule schedule = new StoreSchedule();
        schedule.dayOfWeek = day;
        schedule.reschedule(open, opening, closing);
        return schedule;
    }

    public void reschedule(boolean open, LocalTime opening, LocalTime closing) {
        isOpen = open;
        openingTime = opening;
        closingTime = closing;
        validateHours();
    }
}
