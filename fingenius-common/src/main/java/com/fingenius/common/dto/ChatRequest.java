package com.fingenius.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Incoming chat request from frontend.
 */
public record ChatRequest(
        @NotBlank(message = "Message cannot be blank")
        @Size(max = 4000, message = "Message too long")
        String message,

        String sessionId,
        String userId,
        boolean streaming
) {}
