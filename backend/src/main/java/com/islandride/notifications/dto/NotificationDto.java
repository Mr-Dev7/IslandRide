package com.islandride.notifications.dto;

import java.time.Instant;

public record NotificationDto(
        String publicId,
        String title,
        String body,
        String category,
        String referenceId,
        String targetUrl,
        boolean isRead,
        Instant readAt,
        Instant createdAt
) {}

