package com.islandride.administration.service;

import com.islandride.administration.dto.AdminPartnerDtos.AdminPartnerSummaryDto;
import com.islandride.booking.domain.BookingStatus;
import com.islandride.booking.repository.BookingRepository;
import com.islandride.core.exception.BusinessRuleException;
import com.islandride.core.exception.ResourceNotFoundException;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.domain.UserStatus;
import com.islandride.identityaccess.dto.UserDto;
import com.islandride.identityaccess.repository.UserRepository;
import com.islandride.identityaccess.service.AuthService;
import com.islandride.inventory.repository.VehicleRepository;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.VerificationStatus;
import com.islandride.partner.dto.BusinessDto;
import com.islandride.partner.repository.BusinessRepository;
import com.islandride.partner.service.PartnerService;
import com.islandride.notifications.service.NotificationDispatchService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AdminManagementService {

    private final UserRepository userRepository;
    private final BusinessRepository businessRepository;
    private final PartnerService partnerService;
    private final NotificationDispatchService notificationDispatchService;
    private final AuditLogService auditLogService;
    private final VehicleRepository vehicleRepository;
    private final BookingRepository bookingRepository;

    public AdminManagementService(UserRepository userRepository,
                                  BusinessRepository businessRepository,
                                  PartnerService partnerService,
                                  NotificationDispatchService notificationDispatchService,
                                  AuditLogService auditLogService,
                                  VehicleRepository vehicleRepository,
                                  BookingRepository bookingRepository) {
        this.userRepository = userRepository;
        this.businessRepository = businessRepository;
        this.partnerService = partnerService;
        this.notificationDispatchService = notificationDispatchService;
        this.auditLogService = auditLogService;
        this.vehicleRepository = vehicleRepository;
        this.bookingRepository = bookingRepository;
    }

    @Transactional(readOnly = true)
    public List<UserDto> listAllUsers() {
        return userRepository.findAll().stream()
                .map(user -> AuthService.toUserDto(user, null))
                .collect(Collectors.toList());
    }

    @Transactional
    public UserDto updateUserStatus(Long userId, UserStatus newStatus) {
        return updateUserStatus(null, userId, newStatus, null);
    }

    @Transactional
    public UserDto updateUserStatus(Long adminUserId, Long userId, UserStatus newStatus, String reason) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        UserStatus oldStatus = user.getStatus();
        user.setStatus(newStatus);
        User saved = userRepository.save(user);

        if (adminUserId != null) {
            auditLogService.record(
                    adminUserId,
                    "ADMIN_UPDATE_USER_STATUS",
                    "User",
                    saved.getPublicId(),
                    Map.of("status", oldStatus.name()),
                    Map.of("status", newStatus.name(), "reason", reason != null ? reason : "")
            );
        }

        return AuthService.toUserDto(saved, null);
    }

    @Transactional
    public BusinessDto verifyPartnerBusiness(Long businessId, VerificationStatus newStatus, String rejectionReason) {
        return verifyPartnerBusiness(null, businessId, newStatus, rejectionReason);
    }

    @Transactional
    public BusinessDto verifyPartnerBusiness(Long adminUserId, Long businessId, VerificationStatus newStatus, String rejectionReason) {
        Business business = businessRepository.findById(businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Business not found: " + businessId));

        VerificationStatus oldStatus = business.getVerificationStatus();
        business.setVerificationStatus(newStatus);
        if (newStatus == VerificationStatus.REJECTED) {
            if (rejectionReason == null || rejectionReason.isBlank()) {
                throw new BusinessRuleException("A rejection reason is required when rejecting partner verification.");
            }
            business.setRejectionReason(rejectionReason.trim());
        } else {
            business.setRejectionReason(null);
        }

        Business saved = businessRepository.save(business);

        if (adminUserId != null) {
            auditLogService.record(
                    adminUserId,
                    "VERIFY_PARTNER_BUSINESS",
                    "Business",
                    saved.getPublicId(),
                    Map.of("status", oldStatus.name()),
                    Map.of("status", newStatus.name(), "rejectionReason", rejectionReason != null ? rejectionReason : "")
            );
        }

        if (newStatus == VerificationStatus.APPROVED) {
            notificationDispatchService.sendInAppNotification(
                    business.getOwnerUser().getId(),
                    "Business Profile Approved",
                    "Congratulations! Your partner business profile has been approved. You can now list and activate vehicles on IslandRide.",
                    "BUSINESS_KYC",
                    business.getPublicId(),
                    "/partner"
            );
        } else if (newStatus == VerificationStatus.REJECTED) {
            notificationDispatchService.sendInAppNotification(
                    business.getOwnerUser().getId(),
                    "Business Application Rejected",
                    "Your partner business application was rejected: " + rejectionReason + ". Please review your compliance documents and resubmit.",
                    "BUSINESS_KYC",
                    business.getPublicId(),
                    "/partner/profile"
            );
        }

        return partnerService.toBusinessDto(saved);
    }

    @Transactional(readOnly = true)
    public List<BusinessDto> listBusinessesByStatus(VerificationStatus status) {
        List<Business> businesses = (status != null) 
                ? businessRepository.findByVerificationStatus(status)
                : businessRepository.findAll();

        return businesses.stream()
                .map(partnerService::toBusinessDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Page<AdminPartnerSummaryDto> listPartnersPaginated(String search, VerificationStatus status, Pageable pageable) {
        String trimmedSearch = (search != null && !search.isBlank()) ? search.trim() : null;
        Page<Business> businesses = businessRepository.findBusinessesFiltered(status, trimmedSearch, pageable);
        return businesses.map(this::toAdminSummaryDto);
    }

    @Transactional(readOnly = true)
    public AdminPartnerSummaryDto getPartnerDetail(Long businessId) {
        Business business = businessRepository.findById(businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Business not found: " + businessId));
        return toAdminSummaryDto(business);
    }

    @Transactional
    public BusinessDto suspendPartnerBusiness(Long adminUserId, Long businessId, String reason) {
        Business business = businessRepository.findById(businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Business not found: " + businessId));

        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("A reason is required to suspend a partner business.");
        }

        VerificationStatus oldStatus = business.getVerificationStatus();
        business.setVerificationStatus(VerificationStatus.SUSPENDED);
        business.setRejectionReason(reason.trim());
        Business saved = businessRepository.save(business);

        auditLogService.record(
                adminUserId,
                "SUSPEND_PARTNER_BUSINESS",
                "Business",
                saved.getPublicId(),
                Map.of("status", oldStatus.name()),
                Map.of("status", VerificationStatus.SUSPENDED.name(), "reason", reason.trim())
        );

        notificationDispatchService.sendInAppNotification(
                business.getOwnerUser().getId(),
                "Partner Business Suspended",
                "Your partner account has been suspended: " + reason.trim() + ". Please contact platform operations.",
                "BUSINESS_KYC",
                business.getPublicId(),
                "/partner/profile"
        );

        return partnerService.toBusinessDto(saved);
    }

    @Transactional
    public BusinessDto reactivatePartnerBusiness(Long adminUserId, Long businessId, String reason) {
        Business business = businessRepository.findById(businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Business not found: " + businessId));

        VerificationStatus oldStatus = business.getVerificationStatus();
        business.setVerificationStatus(VerificationStatus.APPROVED);
        business.setRejectionReason(null);
        Business saved = businessRepository.save(business);

        auditLogService.record(
                adminUserId,
                "REACTIVATE_PARTNER_BUSINESS",
                "Business",
                saved.getPublicId(),
                Map.of("status", oldStatus.name()),
                Map.of("status", VerificationStatus.APPROVED.name(), "reason", reason != null ? reason : "Reactivated by admin")
        );

        notificationDispatchService.sendInAppNotification(
                business.getOwnerUser().getId(),
                "Partner Business Reactivated",
                "Your partner account has been reactivated. Your vehicles are now accessible for public rentals.",
                "BUSINESS_KYC",
                business.getPublicId(),
                "/partner"
        );

        return partnerService.toBusinessDto(saved);
    }

    @Transactional
    public BusinessDto createPartnerBusinessManually(Long adminUserId, com.islandride.administration.dto.AdminPartnerDtos.AdminCreatePartnerRequest request) {
        BusinessDto created = partnerService.createPartnerManually(request);
        auditLogService.record(
                adminUserId,
                "MANUAL_PARTNER_CREATED",
                "Business",
                created.publicId(),
                null,
                Map.of("tradeName", created.tradeName(), "autoVerify", request.autoVerify())
        );
        return created;
    }

    private AdminPartnerSummaryDto toAdminSummaryDto(Business b) {
        String ownerName = (b.getOwnerUser() != null)
                ? (b.getOwnerUser().getFirstName() + " " + b.getOwnerUser().getLastName()).trim()
                : "Unknown";
        String ownerEmail = (b.getOwnerUser() != null) ? b.getOwnerUser().getEmail() : null;
        String ownerPhone = (b.getOwnerUser() != null) ? b.getOwnerUser().getPhone() : null;

        long vehicleCount = vehicleRepository.countByBusinessIdInAndDeletedAtIsNull(List.of(b.getId()));
        long activeBookings = bookingRepository.countByBusinessIdInAndStatusIn(
                List.of(b.getId()),
                List.of(BookingStatus.CONFIRMED, BookingStatus.ACTIVE)
        );

        return new AdminPartnerSummaryDto(
                b.getId(),
                b.getPublicId(),
                b.getLegalName(),
                b.getTradeName(),
                b.getGstin(),
                b.getPanNumber(),
                b.getVerificationStatus() != null ? b.getVerificationStatus().name() : null,
                b.getRejectionReason(),
                ownerName,
                ownerEmail,
                ownerPhone,
                vehicleCount,
                activeBookings,
                b.getCreatedAt()
        );
    }
}
