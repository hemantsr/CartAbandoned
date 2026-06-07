package com.example.cartabandoned.scheduler;

import com.fasterxml.jackson.databind.JsonNode;

public interface ScheduleCallbackHandler {
    String callbackUrl();
    void handle(JsonNode payload);
}
