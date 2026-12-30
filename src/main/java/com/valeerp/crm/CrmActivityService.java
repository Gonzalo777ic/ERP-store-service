package com.valeerp.crm;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.notification.CommercialNotifications;
import com.valeerp.kernel.TimeProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CrmActivityService {

    private final CrmActivityRepository activityRepository;
    private final CrmOpportunityService opportunityService;
    private final TimeProvider timeProvider;
    private final CommercialNotifications notifications;

    public CrmActivityService(CrmActivityRepository activityRepository,
                              CrmOpportunityService opportunityService,
                              TimeProvider timeProvider,
                              CommercialNotifications notifications) {
        this.notifications = notifications;
        this.activityRepository = activityRepository;
        this.opportunityService = opportunityService;
        this.timeProvider = timeProvider;
    }

    public List<CrmActivity> listForOpportunity(Long opportunityId) {
        opportunityService.require(opportunityId);
        return activityRepository.findByOpportunityIdOrderByCreatedAtDesc(opportunityId);
    }

    public Page<CrmActivity> list(Long opportunityId, ActivityStatus status, Pageable pageable) {
        if (opportunityId != null && status != null) {
            opportunityService.require(opportunityId);
            return activityRepository.findByOpportunityIdAndStatus(opportunityId, status, pageable);
        }
        if (opportunityId != null) {
            opportunityService.require(opportunityId);
            return activityRepository.findByOpportunityId(opportunityId, pageable);
        }
        if (status != null) {
            return activityRepository.findByStatus(status, pageable);
        }
        return activityRepository.findAll(pageable);
    }

    public CrmActivity require(Long id) {
        return activityRepository.findById(id)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Actividad no encontrada"));
    }

    @Transactional
    public CrmActivity schedule(Long opportunityId, ActivityCreateRequest request) {
        CrmOpportunity opportunity = opportunityService.require(opportunityId);
        if (!opportunity.getStatus().isOpen()) {
            throw new DomainException("No se pueden programar actividades en una oportunidad cerrada");
        }
        CrmActivity activity = CrmActivity.schedule(
                opportunity.getId(),
                ActivityType.require(request.type()),
                request.subject(),
                request.notes(),
                request.dueAt(),
                timeProvider.now()
        );
        activity.changeReminder(request.reminderAt());
        activity.assignTo(request.assigneeUserId());
        return saveAssigned(activity, null);
    }

    @Transactional
    public CrmActivity reschedule(Long id, ActivityUpdateRequest request) {
        CrmActivity activity = require(id);
        Long previous = activity.getAssigneeUserId();
        activity.reschedule(request.subject(), request.notes(), request.dueAt());
        activity.changeReminder(request.reminderAt());
        if (request.assigneeUserId() != null) {
            activity.assignTo(request.assigneeUserId());
        }
        return saveAssigned(activity, previous);
    }

    private CrmActivity saveAssigned(CrmActivity activity, Long previous) {
        CrmActivity saved = activityRepository.save(activity);
        notifications.crmActivityAssigned(saved.getId(), saved.getOpportunityId(), saved.getSubject(), previous,
                saved.getAssigneeUserId(), timeProvider.now());
        return saved;
    }

    @Transactional
    public CrmActivity dismissReminder(Long id) {
        CrmActivity activity = require(id);
        activity.dismissReminder(timeProvider.now());
        return activityRepository.save(activity);
    }

    @Transactional
    public CrmActivity complete(Long id, ActivityCompleteRequest request) {
        CrmActivity activity = require(id);
        activity.complete(timeProvider.now(), request == null ? null : request.notes());
        return activityRepository.save(activity);
    }

    @Transactional
    public CrmActivity cancel(Long id, ActivityCancelRequest request) {
        CrmActivity activity = require(id);
        String reason = request == null ? null : request.reason();
        activity.cancel(timeProvider.now(), reason);
        return activityRepository.save(activity);
    }
}
