package com.example.cartabandoned.campaign;

import java.time.Duration;

public record CampaignMilestoneConfig(
        String milestoneId,
        int sequenceNumber,
        Duration delayFromEnrollment,
        Channel channel,
        String templateSubject,
        String templateBody,
        boolean active
) {
}
