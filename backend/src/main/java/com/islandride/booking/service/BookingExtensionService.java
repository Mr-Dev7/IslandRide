package com.islandride.booking.service;

import com.islandride.booking.domain.Booking;
import com.islandride.booking.domain.BookingExtensionRequest;
import com.islandride.booking.domain.BookingModification;
import com.islandride.booking.domain.BookingStatus;
import com.islandride.booking.domain.PaymentMode;
import com.islandride.booking.dto.BookingExtensionDtos;
import com.islandride.booking.repository.BookingExtensionRequestRepository;
import com.islandride.booking.repository.BookingModificationRepository;
import com.islandride.booking.repository.BookingRepository;
import com.islandride.core.exception.BusinessRuleException;
import com.islandride.core.exception.ConflictException;
import com.islandride.core.exception.ResourceNotFoundException;
import com.islandride.core.security.TenantSecurityService;
import com.islandride.core.security.UserPrincipal;
import com.islandride.inventory.domain.AvailabilityBlockStatus;
import com.islandride.inventory.domain.Vehicle;
import com.islandride.inventory.domain.VehicleUnavailability;
import com.islandride.inventory.repository.VehicleRepository;
import com.islandride.inventory.repository.VehicleUnavailabilityRepository;
import com.islandride.notifications.service.NotificationDispatchService;
import com.islandride.pricing.service.AuthoritativePricingService;
import com.islandride.pricing.service.BookingPolicyService;
import com.islandride.pricing.service.PricingSnapshot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class BookingExtensionService {

    private static final Logger log = LoggerFactory.getLogger(BookingExtensionService.class);

    private final BookingRepository bookingRepository;
    private final VehicleRepository vehicleRepository;
    private final BookingExtensionRequestRepository extensionRequestRepository;
    private final BookingModificationRepository modificationRepository;
    private final VehicleUnavailabilityRepository unavailabilityRepository;
    private final AuthoritativePricingService pricingService;
    private final BookingPolicyService bookingPolicyService;
    private final NotificationDispatchService notificationDispatchService;
    private final TenantSecurityService tenantSecurityService;
    private final com.islandride.commission.service.PartnerLedgerService partnerLedgerService;

    public BookingExtensionService(BookingRepository bookingRepository,
                                   VehicleRepository vehicleRepository,
                                   BookingExtensionRequestRepository extensionRequestRepository,
                                   BookingModificationRepository modificationRepository,
                                   VehicleUnavailabilityRepository unavailabilityRepository,
                                   AuthoritativePricingService pricingService,
                                   BookingPolicyService bookingPolicyService,
                                   NotificationDispatchService notificationDispatchService,
                                   TenantSecurityService tenantSecurityService,
                                   com.islandride.commission.service.PartnerLedgerService partnerLedgerService) {
        this.bookingRepository = bookingRepository;
        this.vehicleRepository = vehicleRepository;
        this.extensionRequestRepository = extensionRequestRepository;
        this.modificationRepository = modificationRepository;
        this.unavailabilityRepository = unavailabilityRepository;
        this.pricingService = pricingService;
        this.bookingPolicyService = bookingPolicyService;
        this.notificationDispatchService = notificationDispatchService;
        this.tenantSecurityService = tenantSecurityService;
        this.partnerLedgerService = partnerLedgerService;
    }

    @Transactional
    public BookingExtensionDtos.BookingExtensionDto requestExtension(Long touristUserId,
                                                                    String bookingPublicId,
                                                                    BookingExtensionDtos.CreateExtensionRequest request) {
        Booking booking = bookingRepository.findByPublicId(bookingPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingPublicId));

        if (!booking.getUser().getId().equals(touristUserId)) {
            throw new ResourceNotFoundException("Booking not found: " + bookingPublicId);
        }

        if (booking.getStatus() != BookingStatus.CONFIRMED && booking.getStatus() != BookingStatus.ACTIVE) {
            throw new BusinessRuleException("Only CONFIRMED or ACTIVE bookings can be extended. Current status: " + booking.getStatus());
        }

        if (request.requestedEndTime() == null || !request.requestedEndTime().isAfter(booking.getEndTime())) {
            throw new BusinessRuleException("Requested extension end time must be strictly after the current return time: " + booking.getEndTime());
        }

        List<BookingExtensionRequest> existingPending = extensionRequestRepository.findByBookingIdAndStatus(booking.getId(), "PENDING");
        if (!existingPending.isEmpty()) {
            throw new BusinessRuleException("A pending extension request already exists for this booking.");
        }

        // Validate vehicle availability during extension period
        Long vehicleId = booking.getVehicle().getId();
        int bufferMinutes = bookingPolicyService.resolveTurnaroundBufferMinutes(booking.getVehicle());
        List<String> nonBlockingStatusNames = BookingStatus.NON_BLOCKING_STATUSES.stream().map(Enum::name).toList();

        List<Booking> conflicts = bookingRepository.findOverlappingBookingsWithBufferExcludingBooking(
                vehicleId,
                booking.getId(),
                booking.getEndTime(),
                request.requestedEndTime(),
                bufferMinutes,
                nonBlockingStatusNames
        );
        if (!conflicts.isEmpty()) {
            throw new ConflictException("Vehicle is not available for the requested extension period due to an existing booking.");
        }

        List<VehicleUnavailability> blocks = unavailabilityRepository.findOverlappingBlocks(
                vehicleId,
                booking.getEndTime(),
                request.requestedEndTime(),
                AvailabilityBlockStatus.ACTIVE
        );
        if (!blocks.isEmpty()) {
            throw new ConflictException("Vehicle has an offline rental or maintenance block during the requested extension period.");
        }

        // Calculate price delta
        long additionalHours = Math.max(1, (Duration.between(booking.getEndTime(), request.requestedEndTime()).toMinutes() + 59) / 60);
        BigDecimal additionalPrice = BigDecimal.ZERO;
        try {
            PaymentMode paymentMode = booking.getPaymentMode() != null ? booking.getPaymentMode() : PaymentMode.FULL;
            PricingSnapshot newQuote = pricingService.calculateQuote(
                    booking.getVehicle(),
                    booking.getStartTime(),
                    request.requestedEndTime(),
                    paymentMode,
                    false,
                    Instant.now()
            );
            additionalPrice = newQuote.totalPayableAmount().subtract(booking.getTotalPayableAmount());
            if (additionalPrice.compareTo(BigDecimal.ZERO) < 0) {
                additionalPrice = BigDecimal.ZERO;
            }
        } catch (Exception ex) {
            log.warn("Authoritative quote calculation failed for extension, falling back to proportional rate: {}", ex.getMessage());
            long totalOriginalHours = Math.max(1, Duration.between(booking.getStartTime(), booking.getEndTime()).toHours());
            BigDecimal hourlyRate = booking.getTotalPayableAmount().divide(BigDecimal.valueOf(totalOriginalHours), 2, java.math.RoundingMode.HALF_UP);
            additionalPrice = hourlyRate.multiply(BigDecimal.valueOf(additionalHours));
        }

        BookingExtensionRequest ext = new BookingExtensionRequest();
        ext.setBooking(booking);
        ext.setOriginalEndTime(booking.getEndTime());
        ext.setRequestedEndTime(request.requestedEndTime());
        ext.setAdditionalHours((int) additionalHours);
        ext.setAdditionalPrice(additionalPrice);
        ext.setStatus("PENDING");
        ext.setNotes(request.notes());
        ext.setCreatedByUserId(touristUserId);

        BookingExtensionRequest saved = extensionRequestRepository.save(ext);

        // Notify partner
        Long partnerOwnerId = booking.getVehicle().getBusiness().getOwnerUser().getId();
        notificationDispatchService.sendInAppNotification(
                partnerOwnerId,
                "Extension Requested: " + booking.getPublicId(),
                "Tourist requested a rental extension until " + request.requestedEndTime() + " (+" + additionalHours + "h). Additional price: ₹" + additionalPrice,
                "BOOKING_EXTENSION",
                saved.getPublicId(),
                "/partner/bookings/" + booking.getPublicId()
        );

        // Notify tourist
        notificationDispatchService.sendInAppNotification(
                touristUserId,
                "Extension Request Submitted: " + booking.getBookingReference(),
                "Your extension request until " + request.requestedEndTime() + " has been sent to the fleet partner for review.",
                "BOOKING_EXTENSION",
                saved.getPublicId(),
                "/tourist/bookings/" + booking.getPublicId()
        );

        log.info("Created extension request {} for booking {}", saved.getPublicId(), booking.getPublicId());
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public BookingExtensionDtos.ExtensionPreviewDto previewExtension(Long touristUserId,
                                                                     String bookingPublicId,
                                                                     Instant requestedEndTime) {
        Booking booking = bookingRepository.findByPublicId(bookingPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingPublicId));

        if (!booking.getUser().getId().equals(touristUserId)) {
            throw new ResourceNotFoundException("Booking not found: " + bookingPublicId);
        }

        if (booking.getStatus() != BookingStatus.CONFIRMED && booking.getStatus() != BookingStatus.ACTIVE) {
            return new BookingExtensionDtos.ExtensionPreviewDto(
                    bookingPublicId,
                    booking.getEndTime(),
                    requestedEndTime,
                    0,
                    BigDecimal.ZERO,
                    false,
                    "Only CONFIRMED or ACTIVE bookings can be extended. Current status: " + booking.getStatus()
            );
        }

        if (requestedEndTime == null || !requestedEndTime.isAfter(booking.getEndTime())) {
            return new BookingExtensionDtos.ExtensionPreviewDto(
                    bookingPublicId,
                    booking.getEndTime(),
                    requestedEndTime,
                    0,
                    BigDecimal.ZERO,
                    false,
                    "Requested return time must be strictly after the current return time: " + booking.getEndTime()
            );
        }

        List<BookingExtensionRequest> existingPending = extensionRequestRepository.findByBookingIdAndStatus(booking.getId(), "PENDING");
        if (!existingPending.isEmpty()) {
            return new BookingExtensionDtos.ExtensionPreviewDto(
                    bookingPublicId,
                    booking.getEndTime(),
                    requestedEndTime,
                    0,
                    BigDecimal.ZERO,
                    false,
                    "A pending extension request already exists for this booking."
            );
        }

        // Validate vehicle availability during extension period
        Long vehicleId = booking.getVehicle().getId();
        int bufferMinutes = bookingPolicyService.resolveTurnaroundBufferMinutes(booking.getVehicle());
        List<String> nonBlockingStatusNames = BookingStatus.NON_BLOCKING_STATUSES.stream().map(Enum::name).toList();

        List<Booking> conflicts = bookingRepository.findOverlappingBookingsWithBufferExcludingBooking(
                vehicleId,
                booking.getId(),
                booking.getEndTime(),
                requestedEndTime,
                bufferMinutes,
                nonBlockingStatusNames
        );
        if (!conflicts.isEmpty()) {
            return new BookingExtensionDtos.ExtensionPreviewDto(
                    bookingPublicId,
                    booking.getEndTime(),
                    requestedEndTime,
                    0,
                    BigDecimal.ZERO,
                    false,
                    "Vehicle is not available for the requested extension period due to an existing booking."
            );
        }

        List<VehicleUnavailability> blocks = unavailabilityRepository.findOverlappingBlocks(
                vehicleId,
                booking.getEndTime(),
                requestedEndTime,
                AvailabilityBlockStatus.ACTIVE
        );
        if (!blocks.isEmpty()) {
            return new BookingExtensionDtos.ExtensionPreviewDto(
                    bookingPublicId,
                    booking.getEndTime(),
                    requestedEndTime,
                    0,
                    BigDecimal.ZERO,
                    false,
                    "Vehicle has an offline rental or maintenance block during the requested extension period."
            );
        }

        long additionalHours = Math.max(1, (Duration.between(booking.getEndTime(), requestedEndTime).toMinutes() + 59) / 60);
        BigDecimal additionalPrice = BigDecimal.ZERO;
        try {
            PaymentMode paymentMode = booking.getPaymentMode() != null ? booking.getPaymentMode() : PaymentMode.FULL;
            PricingSnapshot newQuote = pricingService.calculateQuote(
                    booking.getVehicle(),
                    booking.getStartTime(),
                    requestedEndTime,
                    paymentMode,
                    false,
                    Instant.now()
            );
            additionalPrice = newQuote.totalPayableAmount().subtract(booking.getTotalPayableAmount());
            if (additionalPrice.compareTo(BigDecimal.ZERO) < 0) {
                additionalPrice = BigDecimal.ZERO;
            }
        } catch (Exception ex) {
            long totalOriginalHours = Math.max(1, Duration.between(booking.getStartTime(), booking.getEndTime()).toHours());
            BigDecimal hourlyRate = booking.getTotalPayableAmount().divide(BigDecimal.valueOf(totalOriginalHours), 2, java.math.RoundingMode.HALF_UP);
            additionalPrice = hourlyRate.multiply(BigDecimal.valueOf(additionalHours));
        }

        return new BookingExtensionDtos.ExtensionPreviewDto(
                bookingPublicId,
                booking.getEndTime(),
                requestedEndTime,
                (int) additionalHours,
                additionalPrice,
                true,
                null
        );
    }

    @Transactional(readOnly = true)
    public List<BookingExtensionDtos.BookingExtensionDto> listExtensionsForPartner(UserPrincipal principal, String status) {
        List<Long> businessIds = tenantSecurityService.getAuthorizedBusinessIds();
        if (businessIds.isEmpty()) {
            return List.of();
        }
        return extensionRequestRepository.findByBusinessIdsAndStatus(businessIds, status)
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<BookingExtensionDtos.BookingExtensionDto> listExtensionsForBooking(UserPrincipal principal, String bookingPublicId) {
        Booking booking = bookingRepository.findByPublicId(bookingPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingPublicId));

        boolean isPartnerAuthorized = tenantSecurityService.hasBusinessAccess(booking.getVehicle().getBusiness().getId());
        boolean isTouristAuthorized = booking.getUser().getId().equals(principal.getId());

        if (!isPartnerAuthorized && !isTouristAuthorized && !principal.hasRole("ROLE_SUPER_ADMIN") && !principal.hasRole("ROLE_OPERATIONS_ADMIN")) {
            throw new ResourceNotFoundException("Booking not found: " + bookingPublicId);
        }

        return extensionRequestRepository.findByBookingIdOrderByCreatedAtDesc(booking.getId())
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public BookingExtensionDtos.BookingExtensionDto approveExtension(UserPrincipal principal, String extensionPublicId) {
        BookingExtensionRequest ext = extensionRequestRepository.findByPublicId(extensionPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Extension request not found: " + extensionPublicId));

        if (!"PENDING".equalsIgnoreCase(ext.getStatus())) {
            throw new BusinessRuleException("Extension request is already " + ext.getStatus());
        }

        Booking booking = ext.getBooking();
        Long businessId = booking.getVehicle().getBusiness().getId();
        tenantSecurityService.requireBookingApprovalAccess(businessId);

        // Canonical lock order: Vehicle -> Booking
        vehicleRepository.findByIdForUpdate(booking.getVehicle().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found."));
        booking = bookingRepository.findByIdForUpdate(booking.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found."));

        // Re-check conflicts
        int bufferMinutes = bookingPolicyService.resolveTurnaroundBufferMinutes(booking.getVehicle());
        List<String> nonBlockingStatusNames = BookingStatus.NON_BLOCKING_STATUSES.stream().map(Enum::name).toList();
        List<Booking> conflicts = bookingRepository.findOverlappingBookingsWithBufferExcludingBooking(
                booking.getVehicle().getId(),
                booking.getId(),
                booking.getEndTime(),
                ext.getRequestedEndTime(),
                bufferMinutes,
                nonBlockingStatusNames
        );
        if (!conflicts.isEmpty()) {
            throw new ConflictException("Cannot approve: vehicle now has an overlapping booking during the extension window.");
        }

        List<VehicleUnavailability> blocks = unavailabilityRepository.findOverlappingBlocks(
                booking.getVehicle().getId(),
                booking.getEndTime(),
                ext.getRequestedEndTime(),
                AvailabilityBlockStatus.ACTIVE
        );
        if (!blocks.isEmpty()) {
            throw new ConflictException("Cannot approve: vehicle now has an offline rental or maintenance block.");
        }

        Instant oldEndTime = booking.getEndTime();
        BigDecimal oldTotal = booking.getTotalPayableAmount();

        booking.setEndTime(ext.getRequestedEndTime());
        booking.setTotalPayableAmount(oldTotal.add(ext.getAdditionalPrice()));
        if (booking.getPickupBalanceDue() != null) {
            booking.setPickupBalanceDue(booking.getPickupBalanceDue().add(ext.getAdditionalPrice()));
        } else {
            booking.setPickupBalanceDue(ext.getAdditionalPrice());
        }
        Booking savedBooking = bookingRepository.save(booking);

        // Record booking modification audit
        BookingModification mod = new BookingModification();
        mod.setBooking(savedBooking);
        mod.setModifiedByUserId(principal.getId());
        mod.setPreviousStartTime(savedBooking.getStartTime());
        mod.setPreviousEndTime(oldEndTime);
        mod.setNewStartTime(savedBooking.getStartTime());
        mod.setNewEndTime(ext.getRequestedEndTime());
        mod.setPreviousPickupLocation(savedBooking.getPickupLocation());
        mod.setPreviousReturnLocation(savedBooking.getReturnLocation());
        mod.setNewPickupLocation(savedBooking.getPickupLocation());
        mod.setNewReturnLocation(savedBooking.getReturnLocation());
        mod.setPreviousTotalPayable(oldTotal);
        mod.setNewTotalPayable(savedBooking.getTotalPayableAmount());
        mod.setPriceDelta(ext.getAdditionalPrice());
        mod.setAdjustmentType("PICKUP_BALANCE_UPDATED");
        mod.setReason("Rental extension approved by partner");
        modificationRepository.save(mod);

        ext.setStatus("APPROVED");
        ext.setDecidedByUserId(principal.getId());
        ext.setDecidedAt(Instant.now());
        BookingExtensionRequest savedExt = extensionRequestRepository.save(ext);

        if (partnerLedgerService != null) {
            partnerLedgerService.recordExtensionEarning(savedExt, principal.getEmail());
        }

        // Notify tourist
        notificationDispatchService.sendInAppNotification(
                booking.getUser().getId(),
                "Rental Extension Approved",
                "Your rental for booking " + booking.getPublicId() + " has been extended until " + ext.getRequestedEndTime() + ". Additional amount payable: ₹" + ext.getAdditionalPrice(),
                "BOOKING_EXTENSION",
                booking.getPublicId(),
                "/tourist/bookings/" + booking.getPublicId()
        );

        log.info("Approved extension request {} for booking {}", extensionPublicId, booking.getPublicId());
        return toDto(savedExt);
    }

    @Transactional
    public BookingExtensionDtos.BookingExtensionDto rejectExtension(UserPrincipal principal,
                                                                    String extensionPublicId,
                                                                    BookingExtensionDtos.ExtensionDecisionRequest req) {
        BookingExtensionRequest ext = extensionRequestRepository.findByPublicId(extensionPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Extension request not found: " + extensionPublicId));

        if (!"PENDING".equalsIgnoreCase(ext.getStatus())) {
            throw new BusinessRuleException("Extension request is already " + ext.getStatus());
        }

        Booking booking = ext.getBooking();
        tenantSecurityService.requireBookingApprovalAccess(booking.getVehicle().getBusiness().getId());

        String reason = (req != null && req.rejectionReason() != null && !req.rejectionReason().isBlank())
                ? req.rejectionReason().trim()
                : "Partner unable to accommodate extended duration.";

        ext.setStatus("REJECTED");
        ext.setRejectionReason(reason);
        ext.setDecidedByUserId(principal.getId());
        ext.setDecidedAt(Instant.now());
        BookingExtensionRequest saved = extensionRequestRepository.save(ext);

        // Notify tourist
        notificationDispatchService.sendInAppNotification(
                booking.getUser().getId(),
                "Rental Extension Declined",
                "Your extension request for booking " + booking.getPublicId() + " was declined: " + reason,
                "BOOKING_EXTENSION",
                booking.getPublicId(),
                "/tourist/bookings/" + booking.getPublicId()
        );

        log.info("Rejected extension request {} for booking {}", extensionPublicId, booking.getPublicId());
        return toDto(saved);
    }

    public BookingExtensionDtos.BookingExtensionDto toDto(BookingExtensionRequest e) {
        return new BookingExtensionDtos.BookingExtensionDto(
                e.getPublicId(),
                e.getBooking().getPublicId(),
                e.getRequestedEndTime(),
                e.getOriginalEndTime(),
                e.getAdditionalHours(),
                e.getAdditionalPrice(),
                e.getStatus(),
                e.getNotes(),
                e.getRejectionReason(),
                e.getCreatedByUserId(),
                e.getDecidedByUserId(),
                e.getDecidedAt(),
                e.getCreatedAt()
        );
    }
}
