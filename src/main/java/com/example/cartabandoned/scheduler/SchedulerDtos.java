package com.example.cartabandoned.scheduler;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;

public class SchedulerDtos {
    public record CreateScheduleRequest(
            @NotNull Instant scheduledAt,
            @NotBlank String callbackUrl,
            @NotNull JsonNode payload
    ) {}

    public record UpdateScheduleRequest(
            @NotNull Instant scheduledAt,
            @NotBlank String callbackUrl,
            @NotNull JsonNode payload
    ) {}

    public record ScheduleResponse(
            String id,
            Instant scheduledAt,
            String callbackUrl,
            JsonNode payload,
            ScheduledEventStatus status,
            String failureReason,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record ProcessDueSchedulesResponse(
            Instant asOf,
            int processedCount,
            int firedCount,
            int failedCount,
            List<String> processedScheduleIds
    ) {}
}
