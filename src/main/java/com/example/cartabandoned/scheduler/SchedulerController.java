package com.example.cartabandoned.scheduler;

import com.example.cartabandoned.common.JsonUtils;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/scheduler/schedules")
public class SchedulerController {
    private final SchedulerService schedulerService;
    private final JsonUtils jsonUtils;

    public SchedulerController(SchedulerService schedulerService, JsonUtils jsonUtils) {
        this.schedulerService = schedulerService;
        this.jsonUtils = jsonUtils;
    }

    @PostMapping
    public SchedulerDtos.ScheduleResponse create(@Valid @RequestBody SchedulerDtos.CreateScheduleRequest request) {
        return toResponse(schedulerService.create(request.scheduledAt(), request.callbackUrl(), request.payload()));
    }

    @GetMapping
    public List<SchedulerDtos.ScheduleResponse> list() {
        return schedulerService.list().stream().map(this::toResponse).toList();
    }

    @GetMapping("/{scheduleId}")
    public SchedulerDtos.ScheduleResponse get(@PathVariable String scheduleId) {
        return toResponse(schedulerService.get(scheduleId));
    }

    @PutMapping("/{scheduleId}")
    public SchedulerDtos.ScheduleResponse update(
            @PathVariable String scheduleId,
            @Valid @RequestBody SchedulerDtos.UpdateScheduleRequest request
    ) {
        return toResponse(schedulerService.update(scheduleId, request.scheduledAt(), request.callbackUrl(), request.payload()));
    }

    @DeleteMapping("/{scheduleId}")
    public SchedulerDtos.ScheduleResponse cancel(@PathVariable String scheduleId) {
        return toResponse(schedulerService.cancel(scheduleId));
    }

    @PostMapping("/process-due")
    public SchedulerDtos.ProcessDueSchedulesResponse processDue(@RequestParam Instant asOf) {
        return schedulerService.processDue(asOf);
    }

    private SchedulerDtos.ScheduleResponse toResponse(ScheduledEventEntity entity) {
        return new SchedulerDtos.ScheduleResponse(
                entity.getId(),
                entity.getScheduledAt(),
                entity.getCallbackUrl(),
                jsonUtils.readTree(entity.getPayloadJson()),
                entity.getStatus(),
                entity.getFailureReason(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
