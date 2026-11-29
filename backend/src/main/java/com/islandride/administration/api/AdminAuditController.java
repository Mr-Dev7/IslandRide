package com.islandride.administration.api;

import com.islandride.administration.domain.AuditLog;
import com.islandride.administration.dto.AuditLogDtos.AuditLogDto;
import com.islandride.administration.repository.AuditLogRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/audit-logs")
@Tag(name = "Platform Audit Logs", description = "Endpoints for reviewing immutable administrative security and operational audit trail")
public class AdminAuditController {

    private final AuditLogRepository auditLogRepository;

    public AdminAuditController(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN', 'FINANCE_ADMIN')")
    @Operation(summary = "List paginated administrative audit logs with filters")
    public ResponseEntity<Page<AuditLogDto>> listAuditLogs(
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String entityName,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

        Page<AuditLog> page = auditLogRepository.findByFilters(action, entityName, search, pageable);
        return ResponseEntity.ok(page.map(this::toDto));
    }

    private AuditLogDto toDto(AuditLog log) {
        String actorEmail = (log.getActorUser() != null) ? log.getActorUser().getEmail() : "system";
        String actorName = (log.getActorUser() != null)
                ? (log.getActorUser().getFirstName() + " " + log.getActorUser().getLastName()).trim()
                : "System Task";

        return new AuditLogDto(
                log.getId(),
                log.getActorUser() != null ? log.getActorUser().getId() : null,
                actorEmail,
                actorName,
                log.getAction(),
                log.getEntityName(),
                log.getEntityId(),
                log.getCorrelationId(),
                log.getIpAddress(),
                log.getUserAgent(),
                log.getOldValues(),
                log.getNewValues(),
                log.getCreatedAt()
        );
    }
}

