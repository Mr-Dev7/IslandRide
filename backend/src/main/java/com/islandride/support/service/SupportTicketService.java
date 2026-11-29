package com.islandride.support.service;

import com.islandride.administration.service.AuditLogService;
import com.islandride.booking.domain.Booking;
import com.islandride.booking.repository.BookingRepository;
import com.islandride.core.exception.ResourceNotFoundException;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.repository.UserRepository;
import com.islandride.notifications.service.NotificationDispatchService;
import com.islandride.support.domain.*;
import com.islandride.support.dto.SupportDtos.*;
import com.islandride.support.repository.SupportTicketRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class SupportTicketService {

    private final SupportTicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final AuditLogService auditLogService;
    private final NotificationDispatchService notificationDispatchService;

    public SupportTicketService(SupportTicketRepository ticketRepository,
                                UserRepository userRepository,
                                BookingRepository bookingRepository,
                                AuditLogService auditLogService,
                                NotificationDispatchService notificationDispatchService) {
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.bookingRepository = bookingRepository;
        this.auditLogService = auditLogService;
        this.notificationDispatchService = notificationDispatchService;
    }

    @Transactional(readOnly = true)
    public Page<SupportTicketSummaryDto> listTicketsAdmin(TicketStatus status, TicketCategory category, String search, Pageable pageable) {
        String trimmedSearch = (search != null && !search.isBlank()) ? search.trim() : null;
        Page<SupportTicket> page = ticketRepository.findByFilters(status, category, trimmedSearch, pageable);
        return page.map(this::toSummaryDto);
    }

    @Transactional(readOnly = true)
    public SupportTicketDetailDto getTicketAdmin(String publicId) {
        SupportTicket ticket = ticketRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "publicId", publicId));
        return toDetailDto(ticket, true);
    }

    @Transactional
    public SupportTicketDetailDto updateTicketStatus(Long adminUserId, String publicId, TicketStatusUpdateRequest req) {
        SupportTicket ticket = ticketRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "publicId", publicId));

        TicketStatus oldStatus = ticket.getStatus();
        ticket.setStatus(req.status());

        if (req.status() == TicketStatus.RESOLVED || req.status() == TicketStatus.CLOSED) {
            ticket.setResolvedAt(Instant.now());
        }

        if (req.resolutionNotes() != null && !req.resolutionNotes().isBlank()) {
            User admin = userRepository.findById(adminUserId).orElse(null);
            ticket.addMessage(admin, "Resolution Note: " + req.resolutionNotes().trim(), null, false);
        }

        SupportTicket saved = ticketRepository.save(ticket);

        auditLogService.record(
                adminUserId,
                "UPDATE_SUPPORT_TICKET_STATUS",
                "SupportTicket",
                saved.getPublicId(),
                Map.of("status", oldStatus.name()),
                Map.of("status", saved.getStatus().name(), "notes", req.resolutionNotes() != null ? req.resolutionNotes() : "")
        );

        notificationDispatchService.sendInAppNotification(
                saved.getUser().getId(),
                "Support Ticket " + saved.getTicketNumber() + " Updated",
                "Your ticket status has been updated to: " + saved.getStatus().name(),
                "SUPPORT_TICKET",
                saved.getPublicId(),
                "/tourist/support"
        );

        return toDetailDto(saved, true);
    }

    @Transactional
    public SupportTicketDetailDto assignTicket(Long adminUserId, String publicId, Long assignToUserId) {
        SupportTicket ticket = ticketRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "publicId", publicId));

        User assignee = userRepository.findById(assignToUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", assignToUserId));

        ticket.setAssignedTo(assignee);
        SupportTicket saved = ticketRepository.save(ticket);

        auditLogService.record(
                adminUserId,
                "ASSIGN_SUPPORT_TICKET",
                "SupportTicket",
                saved.getPublicId(),
                Map.of(),
                Map.of("assignedToUserId", assignToUserId, "assignedToEmail", assignee.getEmail())
        );

        return toDetailDto(saved, true);
    }

    @Transactional
    public SupportTicketDetailDto addMessageAdmin(Long adminUserId, String publicId, TicketMessageRequest req) {
        SupportTicket ticket = ticketRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "publicId", publicId));

        User admin = userRepository.findById(adminUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", adminUserId));

        ticket.addMessage(admin, req.messageText().trim(), req.attachmentUrl(), req.isInternal());
        SupportTicket saved = ticketRepository.save(ticket);

        if (!req.isInternal()) {
            notificationDispatchService.sendInAppNotification(
                    saved.getUser().getId(),
                    "New Reply on Ticket " + saved.getTicketNumber(),
                    "Support has responded to your ticket: " + req.messageText().trim(),
                    "SUPPORT_TICKET",
                    saved.getPublicId(),
                    "/tourist/support"
            );
        }

        return toDetailDto(saved, true);
    }

    @Transactional
    public SupportTicketDetailDto createTicketTourist(Long touristUserId, CreateTicketRequest req) {
        User tourist = userRepository.findById(touristUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", touristUserId));

        Booking linkedBooking = null;
        if (req.bookingPublicId() != null && !req.bookingPublicId().isBlank()) {
            linkedBooking = bookingRepository.findByPublicId(req.bookingPublicId().trim()).orElse(null);
        }

        SupportTicket ticket = new SupportTicket();
        String uniqueSuffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        ticket.setTicketNumber("TKT-" + uniqueSuffix);
        ticket.setUser(tourist);
        ticket.setBooking(linkedBooking);
        ticket.setCategory(req.category());
        ticket.setPriority(req.priority() != null ? req.priority() : TicketPriority.MEDIUM);
        ticket.setSubject(req.subject().trim());
        ticket.setDescription(req.description().trim());
        ticket.setStatus(TicketStatus.OPEN);

        ticket.addMessage(tourist, req.description().trim(), null, false);
        SupportTicket saved = ticketRepository.save(ticket);

        notificationDispatchService.sendInAppNotification(
                tourist.getId(),
                "Support Ticket Created",
                "Your support request " + saved.getTicketNumber() + " has been received. Our team will review it shortly.",
                "SUPPORT_TICKET",
                saved.getPublicId(),
                "/tourist/support"
        );

        return toDetailDto(saved, false);
    }

    @Transactional(readOnly = true)
    public Page<SupportTicketSummaryDto> listTicketsTourist(Long touristUserId, Pageable pageable) {
        return ticketRepository.findByUserIdOrderByCreatedAtDesc(touristUserId, pageable)
                .map(this::toSummaryDto);
    }

    @Transactional(readOnly = true)
    public SupportTicketDetailDto getTicketTourist(Long touristUserId, String publicId) {
        SupportTicket ticket = ticketRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "publicId", publicId));

        if (!ticket.getUser().getId().equals(touristUserId)) {
            throw new AccessDeniedException("You do not have permission to view this support ticket.");
        }

        return toDetailDto(ticket, false);
    }

    @Transactional
    public SupportTicketDetailDto addMessageTourist(Long touristUserId, String publicId, String messageText, String attachmentUrl) {
        SupportTicket ticket = ticketRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "publicId", publicId));

        if (!ticket.getUser().getId().equals(touristUserId)) {
            throw new AccessDeniedException("You do not have permission to update this support ticket.");
        }

        User tourist = userRepository.findById(touristUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", touristUserId));

        ticket.addMessage(tourist, messageText.trim(), attachmentUrl, false);
        if (ticket.getStatus() == TicketStatus.WAITING_FOR_CUSTOMER) {
            ticket.setStatus(TicketStatus.IN_PROGRESS);
        }

        SupportTicket saved = ticketRepository.save(ticket);
        return toDetailDto(saved, false);
    }

    private SupportTicketSummaryDto toSummaryDto(SupportTicket t) {
        String reporterName = (t.getUser().getFirstName() + " " + t.getUser().getLastName()).trim();
        String assignedName = (t.getAssignedTo() != null)
                ? (t.getAssignedTo().getFirstName() + " " + t.getAssignedTo().getLastName()).trim()
                : null;
        String bookingPubId = t.getBooking() != null ? t.getBooking().getPublicId() : null;
        String bookingRef = t.getBooking() != null ? t.getBooking().getBookingReference() : null;

        return new SupportTicketSummaryDto(
                t.getPublicId(),
                t.getTicketNumber(),
                t.getSubject(),
                t.getCategory(),
                t.getPriority(),
                t.getStatus(),
                reporterName,
                t.getUser().getEmail(),
                bookingPubId,
                bookingRef,
                assignedName,
                t.getCreatedAt(),
                t.getUpdatedAt(),
                t.getResolvedAt()
        );
    }

    private SupportTicketDetailDto toDetailDto(SupportTicket t, boolean includeInternalMessages) {
        String reporterName = (t.getUser().getFirstName() + " " + t.getUser().getLastName()).trim();
        String assignedName = (t.getAssignedTo() != null)
                ? (t.getAssignedTo().getFirstName() + " " + t.getAssignedTo().getLastName()).trim()
                : null;
        String bookingPubId = t.getBooking() != null ? t.getBooking().getPublicId() : null;
        String bookingRef = t.getBooking() != null ? t.getBooking().getBookingReference() : null;

        List<TicketMessageDto> messageDtos = t.getMessages().stream()
                .filter(m -> includeInternalMessages || !m.isInternal())
                .map(m -> new TicketMessageDto(
                        m.getId(),
                        m.getSenderUser().getId(),
                        (m.getSenderUser().getFirstName() + " " + m.getSenderUser().getLastName()).trim(),
                        m.getSenderUser().getRoles().stream().findFirst().map(r -> r.getName()).orElse("USER"),
                        m.getMessageText(),
                        m.getAttachmentUrl(),
                        m.isInternal(),
                        m.getCreatedAt()
                ))
                .toList();

        return new SupportTicketDetailDto(
                t.getPublicId(),
                t.getTicketNumber(),
                t.getSubject(),
                t.getDescription(),
                t.getCategory(),
                t.getPriority(),
                t.getStatus(),
                t.getUser().getId(),
                reporterName,
                t.getUser().getEmail(),
                bookingPubId,
                bookingRef,
                t.getAssignedTo() != null ? t.getAssignedTo().getId() : null,
                assignedName,
                messageDtos,
                t.getCreatedAt(),
                t.getUpdatedAt(),
                t.getResolvedAt()
        );
    }
}
