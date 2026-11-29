package com.islandride.administration.dto;

import java.time.Instant;

public final class AuditLogDtos {

    private AuditLogDtos() {}

    public record AuditLogDto(
            Long id,
            Long actorUserId,
            String actorEmail,
            String actorName,
            String action,
            String entityName,
            String entityId,
            String correlationId,
            String ipAddress,
            String userAgent,
            String oldValues,
            String newValues,
            Instant createdAt
    ) {}
}

