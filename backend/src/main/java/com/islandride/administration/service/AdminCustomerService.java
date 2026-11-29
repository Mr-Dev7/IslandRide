package com.islandride.administration.service;

import com.islandride.administration.dto.CustomerDtos.CustomerDetailDto;
import com.islandride.administration.dto.CustomerDtos.CustomerSummaryDto;
import com.islandride.booking.domain.Booking;
import com.islandride.booking.domain.BookingStatus;
import com.islandride.booking.dto.BookingDtos.BookingSummaryDto;
import com.islandride.booking.repository.BookingRepository;
import com.islandride.booking.service.BookingDtoMapper;
import com.islandride.core.exception.BusinessRuleException;
import com.islandride.core.exception.ResourceNotFoundException;
import com.islandride.identityaccess.domain.RoleType;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.domain.UserStatus;
import com.islandride.identityaccess.repository.UserRepository;
import com.islandride.notifications.service.NotificationDispatchService;
import com.islandride.paymentfinance.domain.Payment;
import com.islandride.paymentfinance.dto.PaymentDtos.PaymentSummaryDto;
import com.islandride.paymentfinance.repository.PaymentRepository;
import com.islandride.usermanagement.domain.TouristProfile;
import com.islandride.usermanagement.repository.TouristProfileRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class AdminCustomerService {

    private final UserRepository userRepository;
    private final TouristProfileRepository touristProfileRepository;
    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final BookingDtoMapper bookingDtoMapper;
    private final AuditLogService auditLogService;
    private final NotificationDispatchService notificationDispatchService;

    public AdminCustomerService(UserRepository userRepository,
                                TouristProfileRepository touristProfileRepository,
                                BookingRepository bookingRepository,
                                PaymentRepository paymentRepository,
                                BookingDtoMapper bookingDtoMapper,
                                AuditLogService auditLogService,
                                NotificationDispatchService notificationDispatchService) {
        this.userRepository = userRepository;
        this.touristProfileRepository = touristProfileRepository;
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.bookingDtoMapper = bookingDtoMapper;
        this.auditLogService = auditLogService;
        this.notificationDispatchService = notificationDispatchService;
    }

    @Transactional(readOnly = true)
    public Page<CustomerSummaryDto> listCustomers(String search, UserStatus status, Pageable pageable) {
        Page<User> users = userRepository.findUsersFiltered(
                RoleType.ROLE_TOURIST.name(),
                status,
                (search != null && !search.isBlank()) ? search.trim() : null,
                pageable
        );

        return users.map(this::toSummaryDto);
    }

    @Transactional(readOnly = true)
    public CustomerDetailDto getCustomerDetail(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        Optional<TouristProfile> profileOpt = touristProfileRepository.findByUserId(userId);
        List<Booking> bookings = bookingRepository.findByUserIdOrderByCreatedAtDesc(userId);

        long totalBookings = bookings.size();
        BigDecimal totalSpent = bookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.CONFIRMED || b.getStatus() == BookingStatus.ACTIVE || b.getStatus() == BookingStatus.COMPLETED)
                .map(Booking::getTotalPayableAmount)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new CustomerDetailDto(
                user.getId(),
                user.getPublicId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getPhone(),
                user.getStatus(),
                user.getCreatedAt(),
                totalBookings,
                totalSpent,
                profileOpt.map(TouristProfile::getDrivingLicenseNumber).orElse(null),
                profileOpt.map(TouristProfile::getDrivingLicenseExpiry).orElse(null),
                profileOpt.map(TouristProfile::getVerificationStatus).orElse("UNVERIFIED"),
                profileOpt.map(TouristProfile::getEmergencyContactName).orElse(null),
                profileOpt.map(TouristProfile::getEmergencyContactPhone).orElse(null)
        );
    }

    @Transactional(readOnly = true)
    public Page<BookingSummaryDto> getCustomerBookings(Long userId, Pageable pageable) {
        if (!userRepository.existsById(userId)) {
            throw new ResourceNotFoundException("User", "id", userId);
        }
        return bookingRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(bookingDtoMapper::toSummary);
    }

    @Transactional(readOnly = true)
    public List<PaymentSummaryDto> getCustomerPayments(Long userId) {
        List<Booking> bookings = bookingRepository.findByUserIdOrderByCreatedAtDesc(userId);
        return bookings.stream()
                .flatMap(b -> paymentRepository.findByBookingIdOrderByCreatedAtDesc(b.getId()).stream())
                .map(BookingDtoMapper::toPaymentDto)
                .toList();
    }

    @Transactional
    public CustomerDetailDto updateCustomerStatus(Long adminUserId, Long userId, UserStatus newStatus, String reason) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        if (user.getId().equals(adminUserId)) {
            throw new BusinessRuleException("Administrators cannot alter their own account status.");
        }

        UserStatus oldStatus = user.getStatus();
        user.setStatus(newStatus);
        User saved = userRepository.save(user);

        auditLogService.record(
                adminUserId,
                "UPDATE_CUSTOMER_STATUS",
                "User",
                saved.getPublicId(),
                Map.of("status", oldStatus.name()),
                Map.of("status", newStatus.name(), "reason", reason)
        );

        notificationDispatchService.sendInAppNotification(
                user.getId(),
                "Account Status Updated",
                "Your IslandRide account status has been set to " + newStatus.name() + ". Reason: " + reason,
                "ACCOUNT_STATUS",
                user.getPublicId(),
                "/tourist"
        );

        return getCustomerDetail(saved.getId());
    }

    private CustomerSummaryDto toSummaryDto(User user) {
        List<Booking> bookings = bookingRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        long totalBookings = bookings.size();
        BigDecimal totalSpent = bookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.CONFIRMED || b.getStatus() == BookingStatus.ACTIVE || b.getStatus() == BookingStatus.COMPLETED)
                .map(Booking::getTotalPayableAmount)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new CustomerSummaryDto(
                user.getId(),
                user.getPublicId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getPhone(),
                user.getStatus(),
                user.getCreatedAt(),
                totalBookings,
                totalSpent
        );
    }
}
