package com.example.cartabandoned.campaign;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.Instant;
import java.util.List;

public class CampaignDtos {
    public record CreateCampaignConfigRequest(
            @NotNull CampaignType campaignType,
            @NotBlank String name,
            @NotEmpty List<@Valid CampaignMilestoneConfigRequest> milestones
    ) {}

    public record CampaignMilestoneConfigRequest(
            String milestoneId,
            @Positive int sequenceNumber,
            @NotBlank String delayDuration,
            @NotNull Channel channel,
            @NotBlank String templateSubject,
            @NotBlank String templateBody,
            boolean active
    ) {}

    public record CampaignConfigResponse(
            String id,
            CampaignType campaignType,
            String name,
            CampaignConfigStatus status,
            int version,
            List<CampaignMilestoneConfigResponse> milestones,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record CampaignMilestoneConfigResponse(
            String milestoneId,
            int sequenceNumber,
            String delayDuration,
            Channel channel,
            String templateSubject,
            String templateBody,
            boolean active
    ) {}

    public record EnrollmentResponse(
            String id,
            String campaignConfigId,
            CampaignType campaignType,
            SubjectType subjectType,
            String subjectId,
            String userId,
            Instant enrolledAt,
            EnrollmentStatus status,
            String cancellationReason,
            Instant completedAt
    ) {}

    public record CancelEnrollmentRequest(String reason) {}

    public record MilestoneDueCallbackRequest(@NotBlank String enrollmentId, @NotBlank String milestoneId) {}

    public record MilestoneExecutionResponse(
            String id,
            String enrollmentId,
            String milestoneId,
            int sequenceNumber,
            String scheduleId,
            Instant scheduledAt,
            MilestoneExecutionStatus status,
            Instant firedAt,
            String failureReason
    ) {}
}
