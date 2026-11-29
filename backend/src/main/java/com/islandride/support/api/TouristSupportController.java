package com.islandride.support.api;

import com.islandride.core.security.UserPrincipal;
import com.islandride.support.dto.SupportDtos.CreateTicketRequest;
import com.islandride.support.dto.SupportDtos.SupportTicketDetailDto;
import com.islandride.support.dto.SupportDtos.SupportTicketSummaryDto;
import com.islandride.support.service.SupportTicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/tourist/support/tickets")
@PreAuthorize("hasRole('TOURIST')")
@Tag(name = "Customer Support & Disputes", description = "Endpoints for tourists to submit and view complaints and support tickets")
public class TouristSupportController {

    private final SupportTicketService supportTicketService;

    public TouristSupportController(SupportTicketService supportTicketService) {
        this.supportTicketService = supportTicketService;
    }

    @GetMapping
    @Operation(summary = "List tourist's own support requests and disputes")
    public ResponseEntity<Page<SupportTicketSummaryDto>> listMyTickets(
            @AuthenticationPrincipal UserPrincipal principal,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(supportTicketService.listTicketsTourist(principal.getId(), pageable));
    }

    @PostMapping
    @Operation(summary = "Create a new support ticket or booking-related dispute")
    public ResponseEntity<SupportTicketDetailDto> createTicket(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateTicketRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(supportTicketService.createTicketTourist(principal.getId(), request));
    }

    @GetMapping("/{publicId}")
    @Operation(summary = "View tourist ticket details and conversation thread (internal notes excluded)")
    public ResponseEntity<SupportTicketDetailDto> getMyTicket(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String publicId) {
        return ResponseEntity.ok(supportTicketService.getTicketTourist(principal.getId(), publicId));
    }

    @PostMapping("/{publicId}/messages")
    @Operation(summary = "Post a follow-up reply to an open support ticket")
    public ResponseEntity<SupportTicketDetailDto> addReply(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String publicId,
            @RequestBody Map<String, String> body) {
        String messageText = body.get("messageText");
        String attachmentUrl = body.get("attachmentUrl");
        return ResponseEntity.ok(supportTicketService.addMessageTourist(
                principal.getId(), publicId, messageText != null ? messageText : "", attachmentUrl
        ));
    }
}

