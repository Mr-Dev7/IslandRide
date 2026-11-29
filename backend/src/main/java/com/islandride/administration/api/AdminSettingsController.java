package com.islandride.administration.api;

import com.islandride.administration.dto.SystemSettingDtos.SystemSettingDto;
import com.islandride.administration.dto.SystemSettingDtos.UpdateSettingRequest;
import com.islandride.administration.service.SystemSettingService;
import com.islandride.core.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/settings")
@Tag(name = "Platform Governance Settings", description = "Endpoints for viewing and updating runtime platform configuration")
public class AdminSettingsController {

    private final SystemSettingService systemSettingService;

    public AdminSettingsController(SystemSettingService systemSettingService) {
        this.systemSettingService = systemSettingService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN', 'FINANCE_ADMIN')")
    @Operation(summary = "List all platform configuration and governance parameters")
    public ResponseEntity<List<SystemSettingDto>> listSettings() {
        return ResponseEntity.ok(systemSettingService.getAllSettings());
    }

    @GetMapping("/{key}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN', 'FINANCE_ADMIN')")
    @Operation(summary = "Get a specific platform setting parameter")
    public ResponseEntity<SystemSettingDto> getSetting(@PathVariable String key) {
        return ResponseEntity.ok(systemSettingService.getSetting(key));
    }

    @PutMapping("/{key}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Update a platform setting parameter (Super Admin restricted)")
    public ResponseEntity<SystemSettingDto> updateSetting(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String key,
            @Valid @RequestBody UpdateSettingRequest req) {
        return ResponseEntity.ok(systemSettingService.updateSetting(principal.getId(), key, req.settingValue()));
    }
}

