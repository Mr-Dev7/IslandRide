package com.islandride.administration.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;

public final class SystemSettingDtos {

    private SystemSettingDtos() {}

    public record SystemSettingDto(
            String settingKey,
            String settingValue,
            String description,
            String dataType,
            boolean isPublic,
            String updatedByEmail,
            Instant updatedAt
    ) {}

    public record UpdateSettingRequest(
            @NotBlank(message = "Setting value cannot be blank")
            String settingValue
    ) {}
}

