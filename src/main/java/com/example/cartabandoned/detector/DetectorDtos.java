package com.example.cartabandoned.detector;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public class DetectorDtos {
    public record AbandonmentCheckCallbackRequest(@NotBlank String cartId, @NotNull Instant expectedLastUpdatedAt) {}

    public record AbandonmentCheckScheduleResponse(
            String id,
            String cartId,
            String scheduleId,
            Instant expectedLastUpdatedAt,
            ScheduleReferenceStatus status,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record CartRecoveryMappingResponse(
            String id,
            String cartId,
            String campaignEnrollmentId,
            RecoveryMappingStatus status,
            Instant createdAt,
            Instant updatedAt
    ) {}
}
