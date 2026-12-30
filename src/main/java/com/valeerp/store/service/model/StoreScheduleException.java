package com.valeerp.store.service.model;

import lombok.Getter;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import org.hibernate.annotations.SQLRestriction;

import com.valeerp.kernel.company.CompanyOwnedMaster;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "store_schedule_exceptions")
@SQLRestriction("deleted_at IS NULL")
@Getter
public class StoreScheduleException extends CompanyOwnedMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "exception_date", nullable = false)
    private LocalDate date;

    @JsonProperty("isClosed")
    @Column(name = "is_closed", nullable = false)
    private boolean isClosed;

    @JsonFormat(pattern = "HH:mm")
    @Column(name = "opening_time")
    private LocalTime openingTime;

    @JsonFormat(pattern = "HH:mm")
    @Column(name = "closing_time")
    private LocalTime closingTime;

    @Column(nullable = false)
    private String reason;

    @PrePersist
    @PreUpdate
    private void validate() {
        if (!isClosed) {
            if (openingTime == null || closingTime == null) {
                throw new IllegalArgumentException("Si el local abre en fecha especial, debe definir hora de inicio y fin.");
            }
            if (closingTime.isBefore(openingTime)) {
                throw new IllegalArgumentException("La hora de cierre no puede ser anterior a la de apertura.");
            }
        }
    }

    protected StoreScheduleException() {
    }

    public static StoreScheduleException schedule(StoreMasterData.ScheduleExceptionRequest request) {
        StoreScheduleException exception = new StoreScheduleException();
        exception.date = request.date();
        exception.revise(request);
        return exception;
    }

    public void revise(StoreMasterData.ScheduleExceptionRequest request) {
        isClosed = request.isClosed();
        openingTime = request.openingTime();
        closingTime = request.closingTime();
        reason = request.reason();
        validate();
    }
}
