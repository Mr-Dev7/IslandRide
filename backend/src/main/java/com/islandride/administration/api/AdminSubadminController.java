package com.islandride.administration.api;

import com.islandride.administration.dto.AdminSubadminDtos;
import com.islandride.administration.service.AdminSubadminService;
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
@RequestMapping("/api/v1/admin/subadmins")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@Tag(name = "Admin Subadmin Governance", description = "Super Admin provisioning of subadmins and granular permission checklists")
public class AdminSubadminController {

    private final AdminSubadminService subadminService;

    public AdminSubadminController(AdminSubadminService subadminService) {
        this.subadminService = subadminService;
    }

    @GetMapping
    @Operation(summary = "List all platform subadmin accounts")
    public ResponseEntity<List<AdminSubadminDtos.SubadminUserDto>> listSubadmins() {
        return ResponseEntity.ok(subadminService.listSubadmins());
    }

    @PostMapping
    @Operation(summary = "Provision a new subadmin account with granular permissions (Super Admin only)")
    public ResponseEntity<AdminSubadminDtos.SubadminUserDto> createSubadmin(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AdminSubadminDtos.CreateSubadminRequest request) {
        return ResponseEntity.ok(subadminService.createSubadmin(request, principal));
    }

    @PutMapping("/{id}/permissions")
    @Operation(summary = "Update granular permissions for a subadmin")
    public ResponseEntity<AdminSubadminDtos.SubadminUserDto> updatePermissions(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AdminSubadminDtos.UpdateSubadminPermissionsRequest request) {
        return ResponseEntity.ok(subadminService.updatePermissions(id, request, principal));
    }

    @PatchMapping("/{id}/toggle-status")
    @Operation(summary = "Toggle active/suspended status of a subadmin")
    public ResponseEntity<AdminSubadminDtos.SubadminUserDto> toggleStatus(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(subadminService.toggleSubadminStatus(id, principal));
    }
}

