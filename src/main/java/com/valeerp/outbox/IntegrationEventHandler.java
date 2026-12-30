package com.valeerp.outbox;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Set;

public interface IntegrationEventHandler {

    Set<String> eventTypes();

    void handle(String eventType, JsonNode payload);
}
