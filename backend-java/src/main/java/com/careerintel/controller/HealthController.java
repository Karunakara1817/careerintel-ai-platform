package com.careerintel.controller;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    private final ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;

    public HealthController(ObjectProvider<ChatClient.Builder> chatClientBuilderProvider) {
        this.chatClientBuilderProvider = chatClientBuilderProvider;
    }

    @GetMapping
    public ResponseEntity<HealthStatus> healthCheck() {
        return ResponseEntity.ok(new HealthStatus(
                "UP",
                "CareerIntel AI Backend",
                null,
                Instant.now().toString()
        ));
    }

    @GetMapping("/ai")
    public ResponseEntity<HealthStatus> aiHealthCheck() {
        ChatClient.Builder builder = chatClientBuilderProvider.getIfAvailable();
        if (builder == null) {
            return ResponseEntity.status(503).body(new HealthStatus(
                    "UNAVAILABLE",
                    "CareerIntel AI Backend",
                    "Spring AI chat client is disabled",
                    Instant.now().toString()
            ));
        }
        try {
            String reply = builder.build()
                    .prompt("Reply with exactly two words: Gemini Connected")
                    .call()
                    .content();
            return ResponseEntity.ok(new HealthStatus(
                    "UP",
                    "CareerIntel AI Backend",
                    reply != null ? reply.trim() : "",
                    Instant.now().toString()
            ));
        } catch (Exception ex) {
            return ResponseEntity.status(503).body(new HealthStatus(
                    "ERROR",
                    "CareerIntel AI Backend",
                    ex.getMessage() != null ? ex.getMessage() : "Gemini request failed",
                    Instant.now().toString()
            ));
        }
    }

    public record HealthStatus(
            String status,
            String service,
            String message,
            String timestamp
    ) {}
}
