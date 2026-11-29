package com.islandride.support.dto;

import com.islandride.support.domain.TicketCategory;
import com.islandride.support.domain.TicketPriority;
import com.islandride.support.domain.TicketStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class SupportDtos {

    private SupportDtos() {}

    public record TicketMessageDto(
            Long id,
            Long senderId,
            String senderName,
            String senderRole,
            String messageText,
            String attachmentUrl,
            boolean isInternal,
            Instant createdAt
    ) {}

    public record SupportTicketSummaryDto(
            String publicId,
            String ticketNumber,
            String subject,
            TicketCategory category,
            TicketPriority priority,
            TicketStatus status,
            String reporterName,
            String reporterEmail,
            String bookingPublicId,
            String bookingReference,
            String assignedToName,
            Instant createdAt,
            Instant updatedAt,
            Instant resolvedAt
    ) {}

    public record SupportTicketDetailDto(
            String publicId,
            String ticketNumber,
            String subject,
            String description,
            TicketCategory category,
            TicketPriority priority,
            TicketStatus status,
            Long reporterUserId,
            String reporterName,
            String reporterEmail,
            String bookingPublicId,
            String bookingReference,
            Long assignedToUserId,
            String assignedToName,
            List<TicketMessageDto> messages,
            Instant createdAt,
            Instant updatedAt,
            Instant resolvedAt
    ) {}

    public record CreateTicketRequest(
            @NotBlank(message = "Subject is required")
            @Size(max = 200, message = "Subject cannot exceed 200 characters")
            String subject,

            @NotNull(message = "Category is required")
            TicketCategory category,

            TicketPriority priority,

            @NotBlank(message = "Description is required")
            String description,

            String bookingPublicId
    ) {}

    public record TicketStatusUpdateRequest(
            @NotNull(message = "Status is required")
            TicketStatus status,

            String resolutionNotes
    ) {}

    public record TicketMessageRequest(
            @NotBlank(message = "Message text cannot be blank")
            String messageText,

            String attachmentUrl,

            boolean isInternal
    ) {}

    public record AssignTicketRequest(
            @NotNull(message = "Assigned user ID is required")
            Long assignedToUserId
    ) {}
}

