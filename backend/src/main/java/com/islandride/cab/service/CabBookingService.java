package com.islandride.cab.service;

import com.islandride.cab.domain.CabBooking;
import com.islandride.cab.domain.CabCategory;
import com.islandride.cab.domain.CabDriver;
import com.islandride.cab.domain.CabVehicle;
import com.islandride.cab.dto.CabDtos;
import com.islandride.cab.repository.CabBookingRepository;
import com.islandride.cab.repository.CabCategoryRepository;
import com.islandride.cab.repository.CabDriverRepository;
import com.islandride.cab.repository.CabVehicleRepository;
import com.islandride.core.exception.ResourceNotFoundException;
import com.islandride.geography.domain.Island;
import com.islandride.geography.repository.IslandRepository;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.repository.UserRepository;
import com.islandride.partner.domain.Business;
import com.islandride.partner.repository.BusinessRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.Year;
import java.util.List;

@Service
public class CabBookingService {

    private final CabBookingRepository bookingRepository;
    private final CabCategoryRepository categoryRepository;
    private final CabVehicleRepository vehicleRepository;
    private final CabDriverRepository driverRepository;
    private final IslandRepository islandRepository;
    private final BusinessRepository businessRepository;
    private final UserRepository userRepository;
    private final CabCatalogService catalogService;
    private final SecureRandom random = new SecureRandom();

    public CabBookingService(CabBookingRepository bookingRepository,
                             CabCategoryRepository categoryRepository,
                             CabVehicleRepository vehicleRepository,
                             CabDriverRepository driverRepository,
                             IslandRepository islandRepository,
                             BusinessRepository businessRepository,
                             UserRepository userRepository,
                             CabCatalogService catalogService) {
        this.bookingRepository = bookingRepository;
        this.categoryRepository = categoryRepository;
        this.vehicleRepository = vehicleRepository;
        this.driverRepository = driverRepository;
        this.islandRepository = islandRepository;
        this.businessRepository = businessRepository;
        this.userRepository = userRepository;
        this.catalogService = catalogService;
    }

    @Transactional
    public CabDtos.CabBookingDto createBooking(Long customerUserId, CabDtos.CreateCabBookingRequest request) {
        User customer = userRepository.findById(customerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer user not found: " + customerUserId));

        Island island = islandRepository.findById(request.islandId())
                .orElseThrow(() -> new ResourceNotFoundException("Island not found: " + request.islandId()));

        CabCategory category = categoryRepository.findByCode(request.categoryCode())
                .orElseThrow(() -> new ResourceNotFoundException("Cab category not found: " + request.categoryCode()));

        CabVehicle vehicle = null;
        Business business;

        if (request.cabVehiclePublicId() != null && !request.cabVehiclePublicId().isBlank()) {
            vehicle = vehicleRepository.findByPublicId(request.cabVehiclePublicId())
                    .orElseThrow(() -> new ResourceNotFoundException("Cab vehicle not found: " + request.cabVehiclePublicId()));
            business = vehicle.getBusiness();

            // Verify vehicle is not already booked during this time
            List<CabBooking> conflicts = bookingRepository.findConflictingVehicleBookings(
                    vehicle.getId(), request.pickupTime(), request.returnTime(), null
            );
            if (!conflicts.isEmpty()) {
                throw new IllegalStateException("Vehicle " + vehicle.getTitle() + " is unavailable during the requested time window.");
            }
        } else if (request.businessPublicId() != null && !request.businessPublicId().isBlank()) {
            business = businessRepository.findByPublicId(request.businessPublicId())
                    .orElseThrow(() -> new ResourceNotFoundException("Business not found: " + request.businessPublicId()));
        } else {
            // Find an active business on the island
            business = businessRepository.findAll().stream()
                    .filter(b -> b.getPrimaryIsland() != null && b.getPrimaryIsland().getId().equals(island.getId()))
                    .findFirst()
                    .orElseGet(() -> businessRepository.findAll().stream().findFirst()
                            .orElseThrow(() -> new IllegalStateException("No active transport partners available on this island.")));
        }

        // Authoritative quote computation
        CabDtos.CabQuoteResponse quote = catalogService.calculateAuthoritativeQuote(new CabDtos.CabQuoteRequest(
                island.getId(),
                category.getCode(),
                request.tripPurpose(),
                request.durationType(),
                request.pickupTime(),
                request.returnTime(),
                request.passengerCount(),
                0
        ));

        Duration tripDuration = Duration.between(request.pickupTime(), request.returnTime());
        int hours = Math.max(1, (int) tripDuration.toHours());
        int days = Math.max(1, (hours + 23) / 24);

        CabBooking booking = new CabBooking();
        booking.setBookingReference(generateBookingReference());
        booking.setCustomerUser(customer);
        booking.setBusiness(business);
        booking.setVehicle(vehicle);
        booking.setCategory(category);
        booking.setIsland(island);
        booking.setTripPurpose(request.tripPurpose());
        booking.setDurationType(request.durationType());
        booking.setPickupTime(request.pickupTime());
        booking.setReturnTime(request.returnTime());
        booking.setDurationHours(hours);
        booking.setDurationDays(days);
        booking.setPickupLocationName(request.pickupLocationName());
        booking.setPickupAddress(request.pickupAddress());
        booking.setDestinationName(request.destinationName());
        booking.setDropAddress(request.dropAddress());
        booking.setItineraryNotes(request.itineraryNotes());
        booking.setPassengerCount(request.passengerCount());
        booking.setLuggageCount(request.luggageCount());
        booking.setCustomerName(request.customerName());
        booking.setCustomerPhone(request.customerPhone());
        booking.setCustomerEmail(request.customerEmail());

        booking.setBaseHireAmount(quote.baseHireAmount());
        booking.setDurationRate(quote.durationRate());
        booking.setIncludedKm(quote.includedKm());
        booking.setExtraKmEstimateAmount(quote.extraKmAmount());
        booking.setDriverAllowanceAmount(quote.driverAllowance());
        booking.setApplicableTaxes(quote.applicableTaxes());
        booking.setPlatformCommissionAmount(quote.platformCommission());
        booking.setTotalAmount(quote.totalAmount());
        booking.setPaymentStatus("PAID");
        booking.setTripStatus(vehicle != null ? "CONFIRMED" : "PENDING_DISPATCH");

        CabBooking saved = bookingRepository.save(booking);
        return toBookingDto(saved);
    }

    @Transactional
    public CabDtos.CabBookingDto assignVehicleAndDriver(String bookingPublicId, Long businessId, String vehiclePublicId, String driverPublicId) {
        CabBooking booking = bookingRepository.findByPublicId(bookingPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Cab booking not found: " + bookingPublicId));

        if (!booking.getBusiness().getId().equals(businessId)) {
            throw new IllegalArgumentException("Unauthorized: Booking does not belong to your business.");
        }

        CabVehicle vehicle = vehicleRepository.findByPublicId(vehiclePublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Cab vehicle not found: " + vehiclePublicId));
        if (!vehicle.getBusiness().getId().equals(businessId)) {
            throw new IllegalArgumentException("Vehicle does not belong to your fleet.");
        }

        CabDriver driver = driverRepository.findByPublicId(driverPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Cab driver not found: " + driverPublicId));
        if (!driver.getBusiness().getId().equals(businessId)) {
            throw new IllegalArgumentException("Driver does not belong to your business.");
        }

        // Concurrency Check 1: Overlapping Vehicle assignments
        List<CabBooking> vehicleConflicts = bookingRepository.findConflictingVehicleBookings(
                vehicle.getId(), booking.getPickupTime(), booking.getReturnTime(), booking.getId()
        );
        if (!vehicleConflicts.isEmpty()) {
            throw new IllegalStateException("Vehicle " + vehicle.getTitle() + " (" + vehicle.getRegistrationNumber() +
                    ") is already assigned to trip " + vehicleConflicts.get(0).getBookingReference() + " during this time window.");
        }

        // Concurrency Check 2: Overlapping Driver assignments
        List<CabBooking> driverConflicts = bookingRepository.findConflictingDriverBookings(
                driver.getId(), booking.getPickupTime(), booking.getReturnTime(), booking.getId()
        );
        if (!driverConflicts.isEmpty()) {
            throw new IllegalStateException("Driver " + driver.getFullName() +
                    " is already assigned to trip " + driverConflicts.get(0).getBookingReference() + " during this time window.");
        }

        booking.setVehicle(vehicle);
        booking.setDriver(driver);
        booking.setTripStatus("DRIVER_ASSIGNED");

        CabBooking updated = bookingRepository.save(booking);
        return toBookingDto(updated);
    }

    @Transactional
    public CabDtos.CabBookingDto updateTripStatus(String bookingPublicId, Long businessId, String newStatus) {
        CabBooking booking = bookingRepository.findByPublicId(bookingPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Cab booking not found: " + bookingPublicId));

        if (!booking.getBusiness().getId().equals(businessId)) {
            throw new IllegalArgumentException("Unauthorized: Booking does not belong to your business.");
        }

        booking.setTripStatus(newStatus);
        CabBooking updated = bookingRepository.save(booking);
        return toBookingDto(updated);
    }

    @Transactional(readOnly = true)
    public Page<CabDtos.CabBookingDto> getCustomerBookings(Long customerUserId, Pageable pageable) {
        return bookingRepository.findByCustomerUserIdOrderByCreatedAtDesc(customerUserId, pageable)
                .map(this::toBookingDto);
    }

    @Transactional(readOnly = true)
    public Page<CabDtos.CabBookingDto> getPartnerBookings(Long businessId, Pageable pageable) {
        return bookingRepository.findByBusinessIdOrderByCreatedAtDesc(businessId, pageable)
                .map(this::toBookingDto);
    }

    @Transactional(readOnly = true)
    public CabDtos.CabBookingDto getBookingByReference(String bookingReference) {
        CabBooking booking = bookingRepository.findByBookingReference(bookingReference)
                .orElseThrow(() -> new ResourceNotFoundException("Booking reference not found: " + bookingReference));
        return toBookingDto(booking);
    }

    private String generateBookingReference() {
        int year = Year.now().getValue();
        int num = 10000 + random.nextInt(90000);
        return "IR-CAB-" + year + "-" + num;
    }

    public CabDtos.CabBookingDto toBookingDto(CabBooking b) {
        return new CabDtos.CabBookingDto(
                b.getPublicId(),
                b.getBookingReference(),
                b.getCategory().getCode(),
                b.getCategory().getName(),
                b.getIsland().getId(),
                b.getIsland().getName(),
                b.getBusiness().getTradeName(),
                b.getVehicle() != null ? b.getVehicle().getTitle() : "Vehicle to be assigned",
                b.getVehicle() != null ? b.getVehicle().getRegistrationNumber() : null,
                b.getDriver() != null ? b.getDriver().getFullName() : "Driver to be assigned",
                b.getDriver() != null ? b.getDriver().getPhone() : null,
                b.getTripPurpose(),
                b.getDurationType(),
                b.getPickupTime(),
                b.getReturnTime(),
                b.getDurationHours(),
                b.getDurationDays(),
                b.getPickupLocationName(),
                b.getDestinationName(),
                b.getItineraryNotes(),
                b.getPassengerCount(),
                b.getLuggageCount(),
                b.getCustomerName(),
                b.getCustomerPhone(),
                b.getCustomerEmail(),
                b.getBaseHireAmount(),
                b.getDurationRate(),
                b.getDriverAllowanceAmount(),
                b.getApplicableTaxes(),
                b.getTotalAmount(),
                b.getPaymentStatus(),
                b.getTripStatus(),
                b.getCreatedAt()
        );
    }
}

