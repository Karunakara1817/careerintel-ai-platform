package com.careerintel.dto;

import java.time.Instant;

public record ApiResponse(
        boolean success,
        String message,
        Object data,
        Instant timestamp
) {

    public static ApiResponse ok(String message, Object data) {
        return new ApiResponse(true, message, data, Instant.now());
    }

    public static ApiResponse ok(String message) {
        return new ApiResponse(true, message, null, Instant.now());
    }

    public static ApiResponse error(String message, Object details) {
        return new ApiResponse(false, message, details, Instant.now());
    }

    public static ApiResponse error(String message) {
        return new ApiResponse(false, message, null, Instant.now());
    }
}
