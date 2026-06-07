package com.example.cartabandoned.scheduler;

import com.example.cartabandoned.common.ConflictException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class ScheduleCallbackRegistry {
    private final ObjectProvider<ScheduleCallbackHandler> handlers;

    public ScheduleCallbackRegistry(ObjectProvider<ScheduleCallbackHandler> handlers) {
        this.handlers = handlers;
    }

    public void dispatch(String callbackUrl, com.fasterxml.jackson.databind.JsonNode payload) {
        ScheduleCallbackHandler handler = handlerMap().get(callbackUrl);
        if (handler == null) {
            throw new ConflictException("No callback handler registered for " + callbackUrl);
        }
        handler.handle(payload);
    }

    public boolean hasHandler(String callbackUrl) {
        return handlerMap().containsKey(callbackUrl);
    }

    private Map<String, ScheduleCallbackHandler> handlerMap() {
        return handlers.stream().collect(Collectors.toMap(ScheduleCallbackHandler::callbackUrl, Function.identity()));
    }
}
