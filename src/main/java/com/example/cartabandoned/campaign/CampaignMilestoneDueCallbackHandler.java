package com.example.cartabandoned.campaign;

import com.example.cartabandoned.scheduler.ScheduleCallbackHandler;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

@Component
public class CampaignMilestoneDueCallbackHandler implements ScheduleCallbackHandler {
    private final CampaignOrchestrationService campaignOrchestrationService;

    public CampaignMilestoneDueCallbackHandler(CampaignOrchestrationService campaignOrchestrationService) {
        this.campaignOrchestrationService = campaignOrchestrationService;
    }

    @Override
    public String callbackUrl() {
        return CampaignOrchestrationService.MILESTONE_DUE_CALLBACK;
    }

    @Override
    public void handle(JsonNode payload) {
        campaignOrchestrationService.handleMilestoneDue(
                payload.get("enrollmentId").asText(),
                payload.get("milestoneId").asText()
        );
    }
}
