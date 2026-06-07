package com.example.cartabandoned.scheduler;

import com.example.cartabandoned.common.ConflictException;
import com.example.cartabandoned.common.IdGenerator;
import com.example.cartabandoned.common.JsonUtils;
import com.example.cartabandoned.common.NotFoundException;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class SchedulerService {
    private final ScheduledEventRepository repository;
    private final ScheduleCallbackRegistry callbackRegistry;
    private final JsonUtils jsonUtils;
    private final IdGenerator idGenerator;
    private final Clock clock;

    public SchedulerService(
            ScheduledEventRepository repository,
            ScheduleCallbackRegistry callbackRegistry,
            JsonUtils jsonUtils,
            IdGenerator idGenerator,
            Clock clock
    ) {
        this.repository = repository;
        this.callbackRegistry = callbackRegistry;
        this.jsonUtils = jsonUtils;
        this.idGenerator = idGenerator;
        this.clock = clock;
    }

    @Transactional
    public ScheduledEventEntity create(Instant scheduledAt, String callbackUrl, JsonNode payload) {
        validateCallback(callbackUrl);
        Instant now = Instant.now(clock);
        ScheduledEventEntity entity = new ScheduledEventEntity();
        entity.setId(idGenerator.nextId());
        entity.setScheduledAt(scheduledAt);
        entity.setCallbackUrl(callbackUrl);
        entity.setPayloadJson(jsonUtils.toJson(payload));
        entity.setStatus(ScheduledEventStatus.SCHEDULED);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return repository.save(entity);
    }

    public List<ScheduledEventEntity> list() {
        return repository.findAll();
    }

    public ScheduledEventEntity get(String id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Schedule not found: " + id));
    }

    @Transactional
    public ScheduledEventEntity update(String id, Instant scheduledAt, String callbackUrl, JsonNode payload) {
        validateCallback(callbackUrl);
        ScheduledEventEntity entity = get(id);
        requireScheduled(entity, "Only scheduled events can be updated");
        entity.setScheduledAt(scheduledAt);
        entity.setCallbackUrl(callbackUrl);
        entity.setPayloadJson(jsonUtils.toJson(payload));
        entity.setUpdatedAt(Instant.now(clock));
        return repository.save(entity);
    }

    @Transactional
    public ScheduledEventEntity cancel(String id) {
        ScheduledEventEntity entity = get(id);
        requireScheduled(entity, "Only scheduled events can be cancelled");
        entity.setStatus(ScheduledEventStatus.CANCELLED);
        entity.setUpdatedAt(Instant.now(clock));
        return repository.save(entity);
    }

    @Transactional
    public SchedulerDtos.ProcessDueSchedulesResponse processDue(Instant asOf) {
        List<ScheduledEventEntity> due = repository.findByStatusAndScheduledAtLessThanEqualOrderByScheduledAtAsc(
                ScheduledEventStatus.SCHEDULED,
                asOf
        );
        int fired = 0;
        int failed = 0;
        List<String> ids = new ArrayList<>();
        for (ScheduledEventEntity event : due) {
            ids.add(event.getId());
            try {
                callbackRegistry.dispatch(event.getCallbackUrl(), jsonUtils.readTree(event.getPayloadJson()));
                event.setStatus(ScheduledEventStatus.FIRED);
                event.setFailureReason(null);
                fired++;
            } catch (Exception e) {
                event.setStatus(ScheduledEventStatus.FAILED);
                event.setFailureReason(e.getMessage());
                failed++;
            }
            event.setUpdatedAt(Instant.now(clock));
            repository.save(event);
        }
        return new SchedulerDtos.ProcessDueSchedulesResponse(asOf, due.size(), fired, failed, ids);
    }

    private void validateCallback(String callbackUrl) {
        if (!callbackRegistry.hasHandler(callbackUrl)) {
            throw new ConflictException("No callback handler registered for " + callbackUrl);
        }
    }

    private void requireScheduled(ScheduledEventEntity entity, String message) {
        if (entity.getStatus() != ScheduledEventStatus.SCHEDULED) {
            throw new ConflictException(message);
        }
    }
}
