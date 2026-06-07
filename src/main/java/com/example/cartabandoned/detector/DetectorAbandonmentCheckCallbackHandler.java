package com.example.cartabandoned.detector;

import com.example.cartabandoned.scheduler.ScheduleCallbackHandler;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class DetectorAbandonmentCheckCallbackHandler implements ScheduleCallbackHandler {
    private final AbandonedCartDetectorService detectorService;

    public DetectorAbandonmentCheckCallbackHandler(AbandonedCartDetectorService detectorService) {
        this.detectorService = detectorService;
    }

    @Override
    public String callbackUrl() {
        return AbandonedCartDetectorService.ABANDONMENT_CHECK_CALLBACK;
    }

    @Override
    public void handle(JsonNode payload) {
        detectorService.handleAbandonmentCheck(
                payload.get("cartId").asText(),
                Instant.parse(payload.get("expectedLastUpdatedAt").asText())
        );
    }
}
