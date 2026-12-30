package com.valeerp.crm;

import com.valeerp.kernel.TimeProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Agenda interna de actividades planificadas y recordatorios activos. */
@Service
public class CrmAgendaService {

    private final CrmActivityRepository activityRepository;
    private final CrmOpportunityRepository opportunityRepository;
    private final TimeProvider timeProvider;

    public CrmAgendaService(CrmActivityRepository activityRepository,
                            CrmOpportunityRepository opportunityRepository,
                            TimeProvider timeProvider) {
        this.activityRepository = activityRepository;
        this.opportunityRepository = opportunityRepository;
        this.timeProvider = timeProvider;
    }

    @Transactional(readOnly = true)
    public ActivityAgendaResponse agenda(String rawZone) {
        ZoneId zone = CrmPolicy.zoneOrDefault(rawZone);
        Instant now = timeProvider.now();
        LocalDate date = now.atZone(zone).toLocalDate();
        Instant startOfDay = date.atStartOfDay(zone).toInstant();
        Instant endOfDay = date.plusDays(1).atStartOfDay(zone).toInstant();

        List<CrmActivity> planned = activityRepository.findByStatus(ActivityStatus.PLANNED).stream()
                .sorted(Comparator.comparing(CrmActivity::getDueAt, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        Map<Long, CrmOpportunity> opportunities = opportunityRepository
                .findAllById(planned.stream().map(CrmActivity::getOpportunityId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(CrmOpportunity::getId, Function.identity()));

        List<ActivityAgendaResponse.Item> reminders = new ArrayList<>();
        List<ActivityAgendaResponse.Item> overdue = new ArrayList<>();
        List<ActivityAgendaResponse.Item> today = new ArrayList<>();
        List<ActivityAgendaResponse.Item> upcoming = new ArrayList<>();
        List<ActivityAgendaResponse.Item> unscheduled = new ArrayList<>();

        for (CrmActivity activity : planned) {
            CrmOpportunity opportunity = opportunities.get(activity.getOpportunityId());
            ActivityAgendaResponse.Item item = new ActivityAgendaResponse.Item(
                    ActivityResponse.from(activity),
                    opportunity == null ? null : opportunity.getName(),
                    opportunity == null ? null : opportunity.getPartnerId()
            );
            if (activity.hasActiveReminder(now)) {
                reminders.add(item);
            }
            Instant due = activity.getDueAt();
            if (due == null) {
                unscheduled.add(item);
            } else if (due.isBefore(startOfDay)) {
                overdue.add(item);
            } else if (due.isBefore(endOfDay)) {
                today.add(item);
            } else {
                upcoming.add(item);
            }
        }
        return new ActivityAgendaResponse(date, reminders, overdue, today, upcoming, unscheduled);
    }
}
