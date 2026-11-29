package com.islandride.support.api;

import com.islandride.core.security.UserPrincipal;
import com.islandride.support.domain.TicketCategory;
import com.islandride.support.domain.TicketPriority;
import com.islandride.support.domain.TicketStatus;
import com.islandride.support.dto.SupportDtos.*;
import com.islandride.support.service.SupportTicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/support/tickets")
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN', 'SUPPORT_AGENT')")
@Tag(name = "Dispute & Complaint Management", description = "Endpoints for administering customer and partner support tickets and disputes")
public class AdminSupportController {

    private final SupportTicketService supportTicketService;

    public AdminSupportController(SupportTicketService supportTicketService) {
        this.supportTicketService = supportTicketService;
    }

    @GetMapping
    @Operation(summary = "List paginated support tickets and disputes with status/category/search filters")
    public ResponseEntity<Page<SupportTicketSummaryDto>> listTickets(
            @RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) TicketCategory category,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(supportTicketService.listTicketsAdmin(status, category, search, pageable));
    }

    @GetMapping("/{publicId}")
    @Operation(summary = "Get complete ticket details including full discussion thread and internal staff notes")
    public ResponseEntity<SupportTicketDetailDto> getTicket(@PathVariable String publicId) {
        return ResponseEntity.ok(supportTicketService.getTicketAdmin(publicId));
    }

    @PatchMapping("/{publicId}/status")
    @Operation(summary = "Update ticket status (e.g. UNDER_REVIEW, RESOLVED, CLOSED) with resolution note")
    public ResponseEntity<SupportTicketDetailDto> updateTicketStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String publicId,
            @Valid @RequestBody TicketStatusUpdateRequest request) {
        return ResponseEntity.ok(supportTicketService.updateTicketStatus(principal.getId(), publicId, request));
    }

    @PostMapping("/{publicId}/assign")
    @Operation(summary = "Assign a ticket to an administrative user or support agent")
    public ResponseEntity<SupportTicketDetailDto> assignTicket(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String publicId,
            @Valid @RequestBody AssignTicketRequest request) {
        return ResponseEntity.ok(supportTicketService.assignTicket(principal.getId(), publicId, request.assignedToUserId()));
    }

    @PostMapping("/{publicId}/messages")
    @Operation(summary = "Add an administrative response or internal staff note to a ticket thread")
    public ResponseEntity<SupportTicketDetailDto> addMessage(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String publicId,
            @Valid @RequestBody TicketMessageRequest request) {
        return ResponseEntity.ok(supportTicketService.addMessageAdmin(principal.getId(), publicId, request));
    }
}

