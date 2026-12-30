package com.valeerp.store.service.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Datos de entrada de los maestros de tienda. */
public final class StoreMasterData {

    private StoreMasterData() {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record AnnouncementRequest(String title, String content, AnnouncementType type,
                                      LocalDateTime startDate, LocalDateTime endDate,
                                      @JsonProperty("isActive") boolean isActive, String targetAudience) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PromotionRequest(String name, String type, BigDecimal discountValue,
                                   LocalDateTime startDate, LocalDateTime endDate,
                                   Boolean isActive, String appliesTo) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ScheduleExceptionRequest(LocalDate date, @JsonProperty("isClosed") boolean isClosed,
                                           @JsonFormat(pattern = "HH:mm") LocalTime openingTime,
                                           @JsonFormat(pattern = "HH:mm") LocalTime closingTime,
                                           String reason) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ScheduleRequest(@JsonFormat(pattern = "HH:mm") LocalTime openingTime,
                                  @JsonFormat(pattern = "HH:mm") LocalTime closingTime,
                                  @JsonProperty("isOpen") boolean isOpen) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record LegalEntityRequest(String legalName, String taxId, String address, String email, String phone,
                                     LegalEntityType type) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PromotionTargetRequest(String targetType, Long targetId) {
    }
}
